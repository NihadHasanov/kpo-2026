package studying.market.common.events;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import studying.market.common.Inputs;
import studying.market.common.Money;

/** Immutable request for payment; eventId is preserved on every redelivery. */
public record PaymentRequested(UUID eventId, UUID orderId, String userId, BigDecimal amount) {
    public PaymentRequested {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(orderId, "orderId");
        userId = Inputs.userId(userId);
        amount = Money.positive(amount);
    }
}
