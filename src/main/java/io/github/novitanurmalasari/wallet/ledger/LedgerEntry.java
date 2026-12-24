package io.github.novitanurmalasari.wallet.ledger;

import java.math.BigDecimal;
import java.time.Instant;

import io.github.novitanurmalasari.wallet.account.Account;
import io.github.novitanurmalasari.wallet.transaction.WalletTransaction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One change to one account's balance: positive for money in, negative for money
 * out. Entries are never updated or deleted, so an account's balance can always
 * be rebuilt as the sum of its entries.
 */
@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id")
    private WalletTransaction transaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "balance_after", nullable = false, precision = 19, scale = 2)
    private BigDecimal balanceAfter;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntry() {
        // for JPA
    }

    public LedgerEntry(WalletTransaction transaction, Account account, BigDecimal amount, BigDecimal balanceAfter,
            Instant now) {
        this.transaction = transaction;
        this.account = account;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.createdAt = now;
    }

    public WalletTransaction getTransaction() {
        return transaction;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
