package studying.market.orders;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import studying.market.common.ApiException;
import studying.market.common.events.*;
import studying.market.common.outbox.OutboxRepository;
import static org.junit.jupiter.api.Assertions.*;
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"app.consumer-enabled=false", "app.publisher-enabled=false"})
class OrderServiceIntegrationTest {
    @Container
    static final PostgreSQLContainer DB = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DB::getJdbcUrl);
        registry.add("spring.datasource.username", DB::getUsername);
        registry.add("spring.datasource.password", DB::getPassword);
    }

    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @Autowired OutboxRepository outbox;

    @Autowired OrderService orders;

    @Test
    @DisplayName("Создание заказа и Outbox-события выполняется атомарно")
    void createTest() {
        String user = UUID.randomUUID().toString();
        Order order = orders.create(user, BigDecimal.TEN, "Кружка");
        assertEquals(OrderStatus.NEW, order.status());
        assertEquals(order, orders.get(user, order.id()));
        assertEquals(1L, db.queryForObject("SELECT count(*) FROM outbox_events WHERE message_key=?", Long.class, order.id().toString()));
    }

    @Test
    @DisplayName("Откат создания заказа не оставляет событие в Outbox")
    void rollbackTest() {
        String user = UUID.randomUUID().toString();
        UUID id = tx.execute(transaction -> {
            Order order = orders.create(user, BigDecimal.ONE, "Тест");
            transaction.setRollbackOnly();
            return order.id();
        });
        assertTrue(orders.list(user).isEmpty());
        assertEquals(0L, db.queryForObject("SELECT count(*) FROM outbox_events WHERE message_key=?", Long.class, id.toString()));
    }

    @Test
    @DisplayName("Статус изменяется один раз; повтор результата идемпотентен")
    void duplicateResultTest() {
        String user = UUID.randomUUID().toString();
        Order order = orders.create(user, BigDecimal.ONE, "Тест");
        var event = new PaymentCompleted(UUID.randomUUID(), order.id(), user, order.amount(), PaymentStatus.FINISHED, null);
        orders.accept(event);
        orders.accept(event);
        assertEquals(OrderStatus.FINISHED, orders.get(user, order.id()).status());
        assertThrows(InvalidEventException.class, () -> orders.accept(new PaymentCompleted(UUID.randomUUID(),
                order.id(), user, order.amount(), PaymentStatus.CANCELLED, PaymentFailure.INSUFFICIENT_FUNDS)));
        assertEquals(OrderStatus.FINISHED, orders.get(user, order.id()).status());
    }

    @Test
    @DisplayName("Чужие заказы не попадают в список и не выдаются по ID")
    void ownershipTest() {
        String user = UUID.randomUUID().toString();
        String other = UUID.randomUUID().toString();
        Order order = orders.create(user, BigDecimal.ONE, "Тест");
        assertTrue(orders.list(other).isEmpty());
        assertEquals(404, assertThrows(ApiException.class, () -> orders.get(other, order.id())).status());
    }

    @Test
    @DisplayName("Некорректный результат не изменяет заказ")
    void invalidResultTest() {
        String user = UUID.randomUUID().toString();
        Order order = orders.create(user, BigDecimal.ONE, "Тест");
        assertThrows(InvalidEventException.class, () -> orders.accept(new PaymentCompleted(UUID.randomUUID(),
                order.id(), user, BigDecimal.TEN, PaymentStatus.FINISHED, null)));
        assertEquals(OrderStatus.NEW, orders.get(user, order.id()).status());
    }

    @Test
    @DisplayName("Истечение lease позволяет повторный захват и защищает от устаревшего worker")
    void leaseTest() {
        // Clear only the pending work of this isolated test database; no publishers are running.
        db.update("DELETE FROM outbox_events");
        String user = UUID.randomUUID().toString();
        orders.create(user, BigDecimal.ONE, "Тест");
        var first = outbox.claim().orElseThrow();
        assertTrue(outbox.claim().isEmpty());
        db.update("UPDATE outbox_events SET locked_until=now()-interval '1 second' WHERE event_id=?", first.eventId());
        var second = outbox.claim().orElseThrow();
        assertEquals(first.eventId(), second.eventId());
        assertNotEquals(first.lockToken(), second.lockToken());
        outbox.sent(first);
        assertEquals(1L, db.queryForObject("SELECT count(*) FROM outbox_events WHERE event_id=? AND published_at IS NULL", Long.class, first.eventId()));
        outbox.sent(second);
        assertEquals(1L, db.queryForObject("SELECT count(*) FROM outbox_events WHERE event_id=? AND published_at IS NOT NULL", Long.class, first.eventId()));
    }
}
