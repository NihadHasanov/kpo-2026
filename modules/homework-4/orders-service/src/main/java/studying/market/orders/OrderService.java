package studying.market.orders;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import studying.market.common.ApiException;
import studying.market.common.Inputs;
import studying.market.common.Money;
import studying.market.common.events.InvalidEventException;
import studying.market.common.events.PaymentCompleted;
import studying.market.common.events.PaymentRequested;
import studying.market.common.events.Topics;
import studying.market.common.outbox.OutboxRepository;
import tools.jackson.databind.json.JsonMapper;

/** Coordinates order use cases without synchronously calling Payments Service. */
@Service
public class OrderService {
    private final OrderRepository orders;
    private final OutboxRepository outbox;
    private final JsonMapper json;

    public OrderService(OrderRepository orders, OutboxRepository outbox, JsonMapper json) {
        this.orders = orders;
        this.outbox = outbox;
        this.json = json;
    }

    /** Atomically creates the order and the request to pay it. */
    @Transactional
    public Order create(String user, BigDecimal amount, String description) {
        user = Inputs.userId(user);
        amount = Money.positive(amount);
        description = Inputs.required(description, 500, "description");
        var order = orders.insert(UUID.randomUUID(), user, amount, description);
        var event = new PaymentRequested(UUID.randomUUID(), order.id(), user, amount);
        outbox.append(event.eventId(), Topics.PAYMENT_REQUESTED, order.id(), json.writeValueAsString(event));
        return order;
    }

    /** Returns the current user's orders, including an empty list. */
    @Transactional(readOnly = true)
    public List<Order> list(String user) { return orders.findAll(Inputs.userId(user)); }

    /** Returns the current status of an owned order. */
    @Transactional(readOnly = true)
    public Order get(String user, UUID id) {
        return orders.find(Inputs.userId(user), id).orElseThrow(() ->
                new ApiException(404, "ORDER_NOT_FOUND", "Order not found"));
    }

    /** Idempotent NEW -> terminal transition; incompatible events are quarantined. */
    @Transactional
    public void accept(PaymentCompleted event) {
        if (orders.complete(event) == 1) { return; }
        Order current = orders.find(event.userId(), event.orderId()).orElseThrow(() ->
                new InvalidEventException("Payment result for an unknown order"));
        if (current.amount().compareTo(event.amount()) != 0
                || !current.status().name().equals(event.status().name())
                || current.failureReason() != event.reason()) {
            throw new InvalidEventException("Conflicting payment result for order " + event.orderId());
        }
        // Already applied: no state change on duplicate delivery.
    }
}
