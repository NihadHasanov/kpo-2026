package studying.market.payments;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import studying.market.common.ApiExceptionHandler;
import studying.market.common.events.KafkaConfiguration;
import studying.market.common.outbox.OutboxConfiguration;

/** Entry point of the payments service. */
@SpringBootApplication
@Import({ApiExceptionHandler.class, KafkaConfiguration.class, OutboxConfiguration.class})
public class PaymentsApplication {
    public static void main(String[] args) {
        SpringApplication.run(PaymentsApplication.class, args);
    }
}
