package io.github.novitanurmalasari.wallet.transaction;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import io.github.novitanurmalasari.wallet.account.Account;
import io.github.novitanurmalasari.wallet.account.AccountNotFoundException;
import io.github.novitanurmalasari.wallet.account.AccountRepository;
import io.github.novitanurmalasari.wallet.ledger.LedgerEntry;
import io.github.novitanurmalasari.wallet.ledger.LedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moves money. Every movement locks the accounts it touches, updates their
 * balances, and writes one transaction plus one ledger entry per balance change,
 * all in a single database transaction.
 */
@Service
public class MoneyMovementService {

    private final AccountRepository accounts;
    private final WalletTransactionRepository transactions;
    private final LedgerEntryRepository ledgerEntries;
    private final Clock clock;

    MoneyMovementService(AccountRepository accounts, WalletTransactionRepository transactions,
            LedgerEntryRepository ledgerEntries, Clock clock) {
        this.accounts = accounts;
        this.transactions = transactions;
        this.ledgerEntries = ledgerEntries;
        this.clock = clock;
    }

    @Transactional
    public WalletTransaction topUp(UUID accountId, BigDecimal amount, String description) {
        Instant now = clock.instant();
        Account account = lock(accountId);
        account.credit(amount, now);

        WalletTransaction tx = transactions.save(WalletTransaction.topUp(account, amount, description, now));
        ledgerEntries.save(new LedgerEntry(tx, account, amount, account.getBalance(), now));
        return tx;
    }

    @Transactional
    public WalletTransaction withdraw(UUID accountId, BigDecimal amount, String description) {
        Instant now = clock.instant();
        Account account = lock(accountId);
        account.debit(amount, now);

        WalletTransaction tx = transactions.save(WalletTransaction.withdrawal(account, amount, description, now));
        ledgerEntries.save(new LedgerEntry(tx, account, amount.negate(), account.getBalance(), now));
        return tx;
    }

    @Transactional
    public WalletTransaction transfer(UUID sourceId, UUID targetId, BigDecimal amount, String description) {
        if (sourceId.equals(targetId)) {
            throw new SameAccountTransferException(sourceId);
        }
        // Always lock in the same order (lowest id first). Two opposite transfers
        // (A to B and B to A) could otherwise each hold one lock and wait forever.
        boolean sourceFirst = sourceId.compareTo(targetId) < 0;
        Account first = lock(sourceFirst ? sourceId : targetId);
        Account second = lock(sourceFirst ? targetId : sourceId);
        Account source = sourceFirst ? first : second;
        Account target = sourceFirst ? second : first;

        if (!source.getCurrency().equals(target.getCurrency())) {
            throw new CurrencyMismatchException(source.getCurrency(), target.getCurrency());
        }

        Instant now = clock.instant();
        source.debit(amount, now);
        target.credit(amount, now);

        WalletTransaction tx = transactions.save(
                WalletTransaction.transfer(source, target, amount, description, now));
        ledgerEntries.save(new LedgerEntry(tx, source, amount.negate(), source.getBalance(), now));
        ledgerEntries.save(new LedgerEntry(tx, target, amount, target.getBalance(), now));
        return tx;
    }

    @Transactional(readOnly = true)
    public WalletTransaction get(UUID transactionId) {
        return transactions.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(transactionId));
    }

    private Account lock(UUID accountId) {
        return accounts.findByIdForUpdate(accountId).orElseThrow(() -> new AccountNotFoundException(accountId));
    }
}
