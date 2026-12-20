package studying.market.common.outbox;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Shared implementation, instantiated against each service's own database. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class OutboxConfiguration {
    @Bean
    public OutboxRepository outboxRepository(JdbcTemplate db) {
        return new OutboxRepository(db);
    }

    @Bean
    @ConditionalOnProperty(name = "app.publisher-enabled", havingValue = "true", matchIfMissing = true)
    public OutboxPublisher outboxPublisher(OutboxRepository repository, KafkaTemplate<String, String> kafka) {
        return new OutboxPublisher(repository, kafka);
    }
}
