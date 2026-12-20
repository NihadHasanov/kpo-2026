package studying.market.common.outbox;

import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;

/** Publishes committed outbox rows and retries recoverable broker failures. */
public class OutboxPublisher {
    private static final Logger LOG = LoggerFactory.getLogger(OutboxPublisher.class);
    private final OutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;

    public OutboxPublisher(OutboxRepository outbox, KafkaTemplate<String, String> kafka) {
        this.outbox = outbox;
        this.kafka = kafka;
    }

    /** Sends a small batch, confirming each row only after broker acknowledgment. */
    @Scheduled(fixedDelayString = "${app.outbox-poll-ms:250}")
    public void publish() {
        for (int i = 0; i < 10; i++) {
            var claimed = outbox.claim();
            if (claimed.isEmpty()) { return; }
            OutboxJob job = claimed.get();
            try {
                kafka.send(job.topic(), job.messageKey(), job.payload()).get(15, TimeUnit.SECONDS);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                // The lease expires even if the process is being stopped.
                return;
            } catch (Exception error) {
                LOG.warn("Kafka publish failed for event {}; will retry", job.eventId(), error);
                outbox.retry(job);
                return;
            }
            // If this write fails, the same event is sent again after lease expiry.
            outbox.sent(job);
        }
    }
}
