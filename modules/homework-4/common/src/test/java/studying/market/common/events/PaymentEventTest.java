package studying.market.common.events;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class PaymentEventTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    @DisplayName("Событие сохраняет идентификаторы и точную сумму при JSON round-trip")
    void roundTripTest() {
        var event = new PaymentRequested(UUID.randomUUID(), UUID.randomUUID(), "student", new BigDecimal("1.10"));
        assertEquals(event, EventJson.read(mapper, mapper.writeValueAsString(event), PaymentRequested.class));
    }

    @Test
    @DisplayName("Некорректный JSON не принимается как событие")
    void malformedTest() {
        assertThrows(InvalidEventException.class, () -> EventJson.read(mapper, "{", PaymentRequested.class));
    }

    @Test
    @DisplayName("Отрицательная сумма в событии отклоняется")
    void negativeAmountTest() {
        assertThrows(IllegalArgumentException.class, () ->
                new PaymentRequested(UUID.randomUUID(), UUID.randomUUID(), "student", new BigDecimal("-1")));
    }

    @Test
    @DisplayName("Успешная оплата не может иметь причину отказа")
    void inconsistentResultTest() {
        assertThrows(IllegalArgumentException.class, () -> new PaymentCompleted(UUID.randomUUID(), UUID.randomUUID(),
                "student", BigDecimal.ONE, PaymentStatus.FINISHED, PaymentFailure.INSUFFICIENT_FUNDS));
    }
}
