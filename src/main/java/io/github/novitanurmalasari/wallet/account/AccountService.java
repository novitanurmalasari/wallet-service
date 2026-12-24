package io.github.novitanurmalasari.wallet.account;

import java.time.Clock;
import java.util.UUID;

import io.github.novitanurmalasari.wallet.account.AccountDtos.AccountResponse;
import io.github.novitanurmalasari.wallet.account.AccountDtos.CreateAccountRequest;
import io.github.novitanurmalasari.wallet.common.PageResponse;
import io.github.novitanurmalasari.wallet.ledger.LedgerEntryRepository;
import io.github.novitanurmalasari.wallet.ledger.LedgerEntryResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accounts;
    private final LedgerEntryRepository ledgerEntries;
    private final Clock clock;

    AccountService(AccountRepository accounts, LedgerEntryRepository ledgerEntries, Clock clock) {
        this.accounts = accounts;
        this.ledgerEntries = ledgerEntries;
        this.clock = clock;
    }

    @Transactional
    public AccountResponse open(CreateAccountRequest request) {
        Account account = new Account(request.ownerName().strip(), request.currency(), clock.instant());
        return AccountResponse.from(accounts.save(account));
    }

    @Transactional(readOnly = true)
    public AccountResponse get(UUID id) {
        return AccountResponse.from(find(id));
    }

    @Transactional
    public AccountResponse changeStatus(UUID id, AccountStatus status) {
        Account account = accounts.findByIdForUpdate(id).orElseThrow(() -> new AccountNotFoundException(id));
        account.changeStatus(status, clock.instant());
        return AccountResponse.from(account);
    }

    /** Ledger entries of one account, newest first. */
    @Transactional(readOnly = true)
    public PageResponse<LedgerEntryResponse> statement(UUID id, int page, int size) {
        find(id);
        return PageResponse.of(
                ledgerEntries.findByAccountIdOrderByIdDesc(id, PageRequest.of(page, size)),
                LedgerEntryResponse::from);
    }

    private Account find(UUID id) {
        return accounts.findById(id).orElseThrow(() -> new AccountNotFoundException(id));
    }
}
