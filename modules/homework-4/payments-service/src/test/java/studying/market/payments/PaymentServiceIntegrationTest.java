package studying.market.payments;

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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"app.consumer-enabled=false", "app.publisher-enabled=false"})
class PaymentServiceIntegrationTest {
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

    @Autowired AccountService accounts;
    @Autowired PaymentService payments;

    private String funded(String amount) {
        String user = UUID.randomUUID().toString();
        accounts.create(user);
        accounts.topUp(user, new BigDecimal(amount));
        return user;
    }

    private PaymentRequested request(String user, String amount) {
        return new PaymentRequested(UUID.randomUUID(), UUID.randomUUID(), user, new BigDecimal(amount));
    }

    private String status(PaymentRequested event) {
        return db.queryForObject("SELECT status FROM payment_operations WHERE order_id=?", String.class, event.orderId());
    }

    private long resultCount(PaymentRequested event) {
        return db.queryForObject("SELECT count(*) FROM outbox_events WHERE message_key=?", Long.class, event.orderId().toString());
    }

    @Test
    @DisplayName("На одного пользователя можно создать только один счёт")
    void oneAccountTest() {
        String user = funded("100");
        assertEquals(409, assertThrows(ApiException.class, () -> accounts.create(user)).status());
        assertEquals(new BigDecimal("100.00"), accounts.get(user).balance());
    }

    @Test
    @DisplayName("Повтор eventId и новый eventId того же заказа не списывают деньги второй раз")
    void duplicatePaymentTest() {
        String user = funded("100");
        var event = request(user, "30");
        payments.accept(event);
        payments.accept(event);
        payments.accept(new PaymentRequested(UUID.randomUUID(), event.orderId(), user, event.amount()));
        assertEquals(new BigDecimal("70.00"), accounts.get(user).balance());
        assertEquals("FINISHED", status(event));
        assertEquals(1L, resultCount(event));
        assertEquals(2L, db.queryForObject("SELECT count(*) FROM inbox_events WHERE order_id=?", Long.class, event.orderId()));
    }

    @Test
    @DisplayName("Недостаток средств отменяет заказ без списания даже после повторной доставки")
    void insufficientFundsTest() {
        String user = funded("10");
        var event = request(user, "30");
        payments.accept(event);
        accounts.topUp(user, new BigDecimal("100"));
        payments.accept(event);
        assertEquals("CANCELLED", status(event));
        assertEquals("INSUFFICIENT_FUNDS", db.queryForObject("SELECT failure_reason FROM payment_operations WHERE order_id=?", String.class, event.orderId()));
        assertEquals(new BigDecimal("110.00"), accounts.get(user).balance());
        assertEquals(1L, resultCount(event));
    }

    @Test
    @DisplayName("Заказ пользователя без счёта получает результат ACCOUNT_NOT_FOUND")
    void missingAccountTest() {
        var event = request(UUID.randomUUID().toString(), "1");
        payments.accept(event);
        assertEquals("CANCELLED", status(event));
        assertEquals("ACCOUNT_NOT_FOUND", db.queryForObject("SELECT failure_reason FROM payment_operations WHERE order_id=?", String.class, event.orderId()));
        assertEquals(1L, resultCount(event));
    }

    @Test
    @DisplayName("Откат транзакции удаляет Inbox, результат и Outbox, возвращая баланс")
    void rollbackTest() {
        String user = funded("100");
        var event = request(user, "20");
        tx.executeWithoutResult(transaction -> {
            payments.accept(event);
            transaction.setRollbackOnly();
        });
        assertEquals(new BigDecimal("100.00"), accounts.get(user).balance());
        assertEquals(0L, resultCount(event));
        assertEquals(0L, db.queryForObject("SELECT count(*) FROM inbox_events WHERE event_id=?", Long.class, event.eventId()));
        assertEquals(0L, db.queryForObject("SELECT count(*) FROM payment_operations WHERE order_id=?", Long.class, event.orderId()));
        payments.accept(event);
        assertEquals(new BigDecimal("80.00"), accounts.get(user).balance());
    }

    @Test
    @DisplayName("Одновременные пополнения и оплаты не теряют изменения баланса")
    void concurrentBalanceTest() throws Exception {
        String user = funded("100");
        var operations = new ArrayList<Callable<Void>>();
        var event = request(user, "3");
        for (int i = 0; i < 10; i++) {
            var unique = request(user, "2");
            operations.add(() -> { accounts.topUp(user, new BigDecimal("5")); return null; });
            operations.add(() -> { payments.accept(unique); return null; });
            operations.add(() -> { payments.accept(event); return null; });
        }
        runConcurrently(operations);
        assertEquals(new BigDecimal("127.00"), accounts.get(user).balance());
        assertEquals(1L, resultCount(event));
    }

    @Test
    @DisplayName("Две конкурентные оплаты не могут одновременно потратить последние деньги")
    void concurrentInsufficientFundsTest() throws Exception {
        String user = funded("50");
        var first = request(user, "40");
        var second = request(user, "40");
        runConcurrently(List.of(() -> { payments.accept(first); return null; },
                () -> { payments.accept(second); return null; }));
        assertEquals(new BigDecimal("10.00"), accounts.get(user).balance());
        assertEquals(1L, List.of(status(first), status(second)).stream().filter("FINISHED"::equals).count());
        assertEquals(1L, List.of(status(first), status(second)).stream().filter("CANCELLED"::equals).count());
    }

    @Test
    @DisplayName("Повтор события с изменённой суммой отклоняется")
    void conflictingEventTest() {
        String user = funded("100");
        var event = request(user, "20");
        payments.accept(event);
        assertThrows(InvalidEventException.class, () -> payments.accept(
                new PaymentRequested(event.eventId(), event.orderId(), user, new BigDecimal("21"))));
        assertEquals(new BigDecimal("80.00"), accounts.get(user).balance());
    }

    private void runConcurrently(List<Callable<Void>> operations) throws Exception {
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(8);
        try {
            var futures = operations.stream().map(operation -> executor.submit(() -> {
                if (!start.await(5, TimeUnit.SECONDS)) { throw new IllegalStateException("Start timeout"); }
                return operation.call();
            })).toList();
            start.countDown();
            for (var future : futures) { future.get(20, TimeUnit.SECONDS); }
        } finally {
            executor.shutdownNow();
        }
    }
}
