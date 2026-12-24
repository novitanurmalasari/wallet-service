package io.github.novitanurmalasari.wallet.account;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AccountDtos {

    private AccountDtos() {
    }

    public record CreateAccountRequest(
            @NotBlank @Size(max = 100) String ownerName,
            @NotBlank @Pattern(regexp = "[A-Z]{3}", message = "must be a 3-letter ISO 4217 code, e.g. IDR") String currency) {
    }

    public record ChangeStatusRequest(@NotNull AccountStatus status) {
    }

    public record AccountResponse(UUID id, String ownerName, String currency, BigDecimal balance,
            AccountStatus status, Instant createdAt, Instant updatedAt) {

        public static AccountResponse from(Account account) {
            return new AccountResponse(account.getId(), account.getOwnerName(), account.getCurrency(),
                    account.getBalance(), account.getStatus(), account.getCreatedAt(), account.getUpdatedAt());
        }
    }
}
