package studying.market.orders;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import studying.market.common.events.EventJson;
import studying.market.common.events.PaymentCompleted;
import studying.market.common.events.Topics;
import tools.jackson.databind.json.JsonMapper;

/** Consumes results; offsets are committed after the database transaction. */
@Component
public class PaymentResultListener {
    private final OrderService orders;
    private final JsonMapper json;

    public PaymentResultListener(OrderService orders, JsonMapper json) {
        this.orders = orders;
        this.json = json;
    }

    /** Processes the message before acknowledging it. */
    @KafkaListener(topics = Topics.PAYMENT_COMPLETED, groupId = "market-orders-v1")
    public void receive(String payload, Acknowledgment acknowledgment) {
        orders.accept(EventJson.read(json, payload, PaymentCompleted.class));
        acknowledgment.acknowledge();
    }
}
