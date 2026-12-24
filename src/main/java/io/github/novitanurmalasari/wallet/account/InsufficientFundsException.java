package io.github.novitanurmalasari.wallet.account;

import java.util.UUID;

import io.github.novitanurmalasari.wallet.common.BusinessException;
import org.springframework.http.HttpStatus;

public class InsufficientFundsException extends BusinessException {

    public InsufficientFundsException(UUID accountId) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "INSUFFICIENT_FUNDS", "Account %s does not have enough balance".formatted(accountId));
    }
}
