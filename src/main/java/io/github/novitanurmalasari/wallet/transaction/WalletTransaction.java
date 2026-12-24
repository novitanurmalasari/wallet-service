package io.github.novitanurmalasari.wallet.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import io.github.novitanurmalasari.wallet.account.Account;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One money movement. Its effect on balances is recorded in ledger entries. */
@Entity
@Table(name = "transactions")
public class WalletTransaction {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionType type;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_account_id")
    private Account sourceAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_account_id")
    private Account targetAccount;

    @Column(length = 255)
    private String description;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WalletTransaction() {
        // for JPA
    }

    private WalletTransaction(TransactionType type, BigDecimal amount, String currency, Account source,
            Account target, String description, Instant now) {
        this.id = UUID.randomUUID();
        this.type = type;
        this.amount = amount;
        this.currency = currency;
        this.sourceAccount = source;
        this.targetAccount = target;
        this.description = description;
        this.createdAt = now;
    }

    static WalletTransaction topUp(Account target, BigDecimal amount, String description, Instant now) {
        return new WalletTransaction(TransactionType.TOP_UP, amount, target.getCurrency(), null, target,
                description, now);
    }

    static WalletTransaction withdrawal(Account source, BigDecimal amount, String description, Instant now) {
        return new WalletTransaction(TransactionType.WITHDRAWAL, amount, source.getCurrency(), source, null,
                description, now);
    }

    static WalletTransaction transfer(Account source, Account target, BigDecimal amount, String description,
            Instant now) {
        return new WalletTransaction(TransactionType.TRANSFER, amount, source.getCurrency(), source, target,
                description, now);
    }

    public UUID getId() {
        return id;
    }

    public TransactionType getType() {
        return type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public UUID getSourceAccountId() {
        return sourceAccount == null ? null : sourceAccount.getId();
    }

    public UUID getTargetAccountId() {
        return targetAccount == null ? null : targetAccount.getId();
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
