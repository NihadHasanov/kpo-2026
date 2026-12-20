package studying.market.common.events;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import studying.market.common.Inputs;
import studying.market.common.Money;

/** Immutable result of a payment operation. */
public record PaymentCompleted(UUID eventId, UUID orderId, String userId, BigDecimal amount,
                               PaymentStatus status, PaymentFailure reason) {
    public PaymentCompleted {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(orderId, "orderId");
        Objects.requireNonNull(status, "status");
        userId = Inputs.userId(userId);
        amount = Money.positive(amount);
        if ((status == PaymentStatus.FINISHED) != (reason == null)) {
            throw new IllegalArgumentException("Inconsistent payment result");
        }
    }
}
