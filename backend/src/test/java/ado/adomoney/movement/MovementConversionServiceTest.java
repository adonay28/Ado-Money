package ado.adomoney.movement;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static ado.adomoney.movement.MovementCurrency.COP;
import static ado.adomoney.movement.MovementCurrency.EUR;
import static ado.adomoney.movement.MovementCurrency.USD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MovementConversionServiceTest {

    private final MovementConversionService service = new MovementConversionService();

    @Test
    void copEquivalentIsRoundedToTwoDecimalsWithHalfUp() {
        BigDecimal result = service.toCop(new BigDecimal("100.005"), COP, null);

        assertEquals(0, new BigDecimal("100.01").compareTo(result));
        assertEquals(2, result.scale());
    }

    @Test
    void usdEquivalentUsesTheCapturedRateAndRoundsHalfUp() {
        BigDecimal result = service.toCop(new BigDecimal("1.005"), USD, BigDecimal.ONE);

        assertEquals(0, new BigDecimal("1.01").compareTo(result));
        assertEquals(2, result.scale());
    }

    @Test
    void usdEquivalentCanEndInTrailingZeroAndStillKeepScaleTwo() {
        BigDecimal result = service.toCop(new BigDecimal("10"), USD, new BigDecimal("4000"));

        assertEquals(0, new BigDecimal("40000.00").compareTo(result));
        assertEquals(2, result.scale());
    }

    @Test
    void eurEquivalentUsesTheCapturedRateAndRoundsHalfUp() {
        BigDecimal result = service.toCop(new BigDecimal("2"), EUR, new BigDecimal("4500.555"));

        assertEquals(0, new BigDecimal("9001.11").compareTo(result));
        assertEquals(2, result.scale());
    }

    @Test
    void eurRequiresAPositiveRate() {
        assertThrows(IllegalArgumentException.class,
                () -> service.toCop(new BigDecimal("10"), EUR, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.toCop(new BigDecimal("10"), EUR, BigDecimal.ZERO));
    }

    @Test
    void usdRequiresAPositiveRate() {
        assertThrows(IllegalArgumentException.class,
                () -> service.toCop(new BigDecimal("10"), USD, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.toCop(new BigDecimal("10"), USD, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> service.toCop(new BigDecimal("10"), USD, new BigDecimal("-1")));
    }

    @Test
    void amountMustBePositive() {
        assertThrows(IllegalArgumentException.class,
                () -> service.toCop(BigDecimal.ZERO, COP, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.toCop(new BigDecimal("-1"), USD, BigDecimal.ONE));
    }
}
