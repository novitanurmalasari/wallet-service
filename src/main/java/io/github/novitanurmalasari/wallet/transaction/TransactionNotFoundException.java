package io.github.novitanurmalasari.wallet.transaction;

import java.util.UUID;

import io.github.novitanurmalasari.wallet.common.BusinessException;
import org.springframework.http.HttpStatus;

public class TransactionNotFoundException extends BusinessException {

    public TransactionNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, "TRANSACTION_NOT_FOUND", "Transaction %s was not found".formatted(id));
    }
}
