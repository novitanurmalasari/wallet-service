package io.github.novitanurmalasari.wallet.transaction;

import java.util.UUID;

import io.github.novitanurmalasari.wallet.common.BusinessException;
import org.springframework.http.HttpStatus;

public class SameAccountTransferException extends BusinessException {

    public SameAccountTransferException(UUID accountId) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "SAME_ACCOUNT_TRANSFER", "Source and target account must be different (%s)".formatted(accountId));
    }
}
