package io.github.novitanurmalasari.wallet.common;

import org.springframework.http.HttpStatus;

/**
 * A request that is well formed but breaks a business rule. Mapped to an
 * RFC 9457 problem response by {@link GlobalExceptionHandler}.
 */
public abstract class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected BusinessException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
