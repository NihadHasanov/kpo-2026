package studying.market.common;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class MoneyTest {
    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "0.001", "100000000000000000", "1e-100"})
    @DisplayName("Некорректная сумма отклоняется без округления")
    void rejectsInvalidAmountTest(String text) {
        assertThrows(IllegalArgumentException.class, () -> Money.positive(new BigDecimal(text)));
    }

    @Test
    @DisplayName("Отсутствующая сумма отклоняется")
    void rejectsNullTest() { assertThrows(IllegalArgumentException.class, () -> Money.positive(null)); }

    @ParameterizedTest
    @ValueSource(strings = {"NaN", "Infinity", "-Infinity"})
    @DisplayName("Специальные значения не представимы в BigDecimal")
    void rejectsNonFiniteTest(String text) { assertThrows(NumberFormatException.class, () -> new BigDecimal(text)); }

    @Test
    @DisplayName("Сумма сохраняет копейки точно")
    void normalizesTest() { assertEquals(new BigDecimal("0.10"), Money.positive(new BigDecimal("0.1"))); }

    @Test
    @DisplayName("Максимальная сумма допустима")
    void maximumTest() { assertEquals(Money.MAX, Money.positive(Money.MAX)); }

    @Test
    @DisplayName("Пополнение не переполняет баланс")
    void overflowTest() { assertThrows(ApiException.class, () -> Money.add(Money.MAX, new BigDecimal("0.01"))); }
}
