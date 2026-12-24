package io.github.novitanurmalasari.wallet.ledger;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import io.github.novitanurmalasari.wallet.transaction.TransactionType;

public record LedgerEntryResponse(UUID transactionId, TransactionType type, BigDecimal amount,
        BigDecimal balanceAfter, String description, Instant createdAt) {

    public static LedgerEntryResponse from(LedgerEntry entry) {
        return new LedgerEntryResponse(entry.getTransaction().getId(), entry.getTransaction().getType(),
                entry.getAmount(), entry.getBalanceAfter(), entry.getTransaction().getDescription(),
                entry.getCreatedAt());
    }
}
