package studying.market.orders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import studying.market.common.Inputs;
import studying.market.common.Money;
import studying.market.common.events.PaymentFailure;

/** Snapshot of an order owned by the Orders Service. */
public record Order(UUID id, String userId, BigDecimal amount, String description,
                    OrderStatus status, PaymentFailure failureReason, Instant createdAt) {
    public Order {
        Objects.requireNonNull(id);
        Objects.requireNonNull(status);
        Objects.requireNonNull(createdAt);
        userId = Inputs.userId(userId);
        amount = Money.positive(amount);
        description = Inputs.required(description, 500, "description");
        if ((status == OrderStatus.CANCELLED) != (failureReason != null)) {
            throw new IllegalArgumentException("Inconsistent order status");
        }
    }
}
