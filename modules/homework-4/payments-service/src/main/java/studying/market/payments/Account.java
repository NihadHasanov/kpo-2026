package studying.market.payments;

import java.math.BigDecimal;
import studying.market.common.Inputs;
import studying.market.common.Money;

/** Account snapshot; balance is never negative or inexact. */
public record Account(String userId, BigDecimal balance) {
    public Account {
        userId = Inputs.userId(userId);
        if (balance == null || balance.signum() < 0 || balance.compareTo(Money.MAX) > 0) {
            throw new IllegalArgumentException("Invalid balance");
        }
        balance = balance.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }
}
