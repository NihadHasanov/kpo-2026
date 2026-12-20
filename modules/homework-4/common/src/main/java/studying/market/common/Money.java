package studying.market.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Monetary values in rubles, stored exactly with two decimal places. */
public final class Money {
    public static final BigDecimal MAX = new BigDecimal("99999999999999999.99");
    private Money() { }

    /** Validates and normalizes a positive amount without rounding it. */
    public static BigDecimal positive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX) > 0) {
            throw new IllegalArgumentException("Amount must be positive and within the supported range");
        }
        // Reject extreme scales before setScale to avoid expensive expansion.
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Amount must have at most two decimal places");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    /** Validates the resulting balance after a top-up. */
    public static BigDecimal add(BigDecimal balance, BigDecimal amount) {
        BigDecimal result = balance.add(positive(amount));
        if (result.compareTo(MAX) > 0) {
            throw new ApiException(409, "BALANCE_LIMIT", "Balance limit exceeded");
        }
        return result;
    }
}
