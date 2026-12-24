package io.github.novitanurmalasari.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import io.github.novitanurmalasari.wallet.account.InsufficientFundsException;
import io.github.novitanurmalasari.wallet.transaction.MoneyMovementService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Hammers a few accounts with many parallel transfers in both directions. With
 * correct locking no money is created or lost, no balance goes below zero, no
 * deadlock happens, and every balance still equals the sum of its ledger entries.
 */
class ConcurrencyTests extends IntegrationTest {

    private static final int ACCOUNTS = 4;
    private static final int TRANSFERS = 400;
    private static final int THREADS = 16;

    @Autowired
    private MoneyMovementService movements;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void parallelTransfersKeepTheBooksBalanced() throws Exception {
        List<UUID> accounts = new ArrayList<>();
        for (int i = 0; i < ACCOUNTS; i++) {
            UUID account = openAccount("Concurrent " + i, "IDR");
            movements.topUp(account, new BigDecimal("1000.00"), "initial");
            accounts.add(account);
        }

        List<Callable<Boolean>> transfers = new ArrayList<>();
        for (int i = 0; i < TRANSFERS; i++) {
            transfers.add(() -> {
                ThreadLocalRandom random = ThreadLocalRandom.current();
                UUID source = accounts.get(random.nextInt(ACCOUNTS));
                UUID target = accounts.get(random.nextInt(ACCOUNTS));
                if (source.equals(target)) {
                    return false;
                }
                BigDecimal amount = BigDecimal.valueOf(random.nextInt(1, 30_000), 2);
                try {
                    movements.transfer(source, target, amount, "load test");
                    return true;
                } catch (InsufficientFundsException expected) {
                    return false;
                }
            });
        }

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        int succeeded = 0;
        try {
            for (Future<Boolean> result : pool.invokeAll(transfers)) {
                if (result.get()) {
                    succeeded++;
                }
            }
        } finally {
            pool.shutdown();
        }

        BigDecimal total = BigDecimal.ZERO;
        for (UUID account : accounts) {
            BigDecimal balance = balanceOf(account);
            BigDecimal ledgerSum = jdbc.queryForObject(
                    "SELECT SUM(amount) FROM ledger_entries WHERE account_id = ?", BigDecimal.class, account);
            assertThat(balance).isGreaterThanOrEqualTo(BigDecimal.ZERO);
            assertThat(balance).isEqualByComparingTo(ledgerSum);
            total = total.add(balance);
        }
        assertThat(total).isEqualByComparingTo(new BigDecimal("4000.00"));

        Integer transferCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM transactions
                WHERE type = 'TRANSFER' AND source_account_id = ANY (?::uuid[])
                """, Integer.class, (Object) accounts.stream().map(UUID::toString).toArray(String[]::new));
        assertThat(transferCount).isEqualTo(succeeded);
        assertThat(succeeded).isPositive();
    }
}
