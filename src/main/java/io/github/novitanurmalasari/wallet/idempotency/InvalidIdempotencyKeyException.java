package io.github.novitanurmalasari.wallet.idempotency;

import io.github.novitanurmalasari.wallet.common.BusinessException;
import org.springframework.http.HttpStatus;

public class InvalidIdempotencyKeyException extends BusinessException {

    public InvalidIdempotencyKeyException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_IDEMPOTENCY_KEY",
                "Idempotency-Key must be 1 to %d visible characters".formatted(IdempotentExecutor.MAX_KEY_LENGTH));
    }
}
