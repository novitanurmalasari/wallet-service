package io.github.novitanurmalasari.wallet.account;

import java.util.UUID;

import io.github.novitanurmalasari.wallet.common.BusinessException;
import org.springframework.http.HttpStatus;

public class AccountNotActiveException extends BusinessException {

    public AccountNotActiveException(UUID accountId) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "ACCOUNT_NOT_ACTIVE", "Account %s is not active".formatted(accountId));
    }
}
