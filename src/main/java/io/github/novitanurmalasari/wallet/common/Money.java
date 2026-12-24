package io.github.novitanurmalasari.wallet.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Money is always handled as BigDecimal with exactly two decimal places. */
public final class Money {

    public static final int SCALE = 2;

    private Money() {
    }

    /**
     * Gives the amount two decimal places ("100" becomes "100.00"). Amounts with
     * more decimals are returned unchanged so validation can reject them.
     */
    public static BigDecimal normalize(BigDecimal amount) {
        if (amount == null || amount.scale() > SCALE) {
            return amount;
        }
        return amount.setScale(SCALE, RoundingMode.UNNECESSARY);
    }
}
