package io.github.novitanurmalasari.wallet.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import io.github.novitanurmalasari.wallet.common.Money;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class TransactionDtos {

    private TransactionDtos() {
    }

    /** Body of a top-up or a withdrawal. */
    public record AmountRequest(
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount,
            @Size(max = 255) String description) {

        public AmountRequest {
            amount = Money.normalize(amount);
        }
    }

    public record TransferRequest(
            @NotNull UUID sourceAccountId,
            @NotNull UUID targetAccountId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount,
            @Size(max = 255) String description) {

        public TransferRequest {
            amount = Money.normalize(amount);
        }
    }

    public record TransactionResponse(UUID id, TransactionType type, BigDecimal amount, String currency,
            UUID sourceAccountId, UUID targetAccountId, String description, Instant createdAt) {

        public static TransactionResponse from(WalletTransaction tx) {
            return new TransactionResponse(tx.getId(), tx.getType(), tx.getAmount(), tx.getCurrency(),
                    tx.getSourceAccountId(), tx.getTargetAccountId(), tx.getDescription(), tx.getCreatedAt());
        }
    }
}
