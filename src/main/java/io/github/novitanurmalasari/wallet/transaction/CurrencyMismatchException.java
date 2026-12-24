package io.github.novitanurmalasari.wallet.transaction;

import io.github.novitanurmalasari.wallet.common.BusinessException;
import org.springframework.http.HttpStatus;

public class CurrencyMismatchException extends BusinessException {

    public CurrencyMismatchException(String a, String b) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "CURRENCY_MISMATCH", "Transfers need both accounts in the same currency (%s and %s)".formatted(a, b));
    }
}
