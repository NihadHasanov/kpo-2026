package studying.market.payments;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import studying.market.common.events.EventJson;
import studying.market.common.events.PaymentRequested;
import studying.market.common.events.Topics;
import tools.jackson.databind.json.JsonMapper;

/** Receives payment requests and acknowledges only after a committed transaction. */
@Component
public class PaymentRequestListener {
    private final PaymentService payments;
    private final JsonMapper json;

    public PaymentRequestListener(PaymentService payments, JsonMapper json) {
        this.payments = payments;
        this.json = json;
    }

    /** Processes or deduplicates a payment request before committing its Kafka offset. */
    @KafkaListener(topics = Topics.PAYMENT_REQUESTED, groupId = "market-payments-v1")
    public void receive(String payload, Acknowledgment acknowledgment) {
        payments.accept(EventJson.read(json, payload, PaymentRequested.class));
        acknowledgment.acknowledge();
    }
}
