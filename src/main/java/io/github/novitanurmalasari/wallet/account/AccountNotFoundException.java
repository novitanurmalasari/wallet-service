package io.github.novitanurmalasari.wallet.account;

import java.util.UUID;

import io.github.novitanurmalasari.wallet.common.BusinessException;
import org.springframework.http.HttpStatus;

public class AccountNotFoundException extends BusinessException {

    public AccountNotFoundException(UUID accountId) {
        super(HttpStatus.NOT_FOUND, "ACCOUNT_NOT_FOUND", "Account %s was not found".formatted(accountId));
    }
}
