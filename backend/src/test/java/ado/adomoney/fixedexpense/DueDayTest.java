package ado.adomoney.fixedexpense;

import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DueDayTest {

    @Test
    void keepsTheStoredDayWhenTheMonthHasIt() {
        assertEquals(31, DueDay.displayedDay(31, YearMonth.of(2027, 1)));
        assertEquals(29, DueDay.displayedDay(29, YearMonth.of(2028, 2)));
        assertEquals(30, DueDay.displayedDay(30, YearMonth.of(2027, 4)));
        assertEquals(1, DueDay.displayedDay(1, YearMonth.of(2027, 2)));
    }

    @Test
    void showsTheLastDayOfAShortMonthWithoutChangingTheStoredDay() {
        int stored = 31;
        assertEquals(28, DueDay.displayedDay(stored, YearMonth.of(2027, 2)));
        assertEquals(29, DueDay.displayedDay(stored, YearMonth.of(2028, 2)));
        assertEquals(30, DueDay.displayedDay(stored, YearMonth.of(2027, 4)));
        assertEquals(30, DueDay.displayedDay(stored, YearMonth.of(2027, 6)));
        assertEquals(30, DueDay.displayedDay(stored, YearMonth.of(2027, 9)));
        assertEquals(30, DueDay.displayedDay(stored, YearMonth.of(2027, 11)));
        assertEquals(31, stored);

        assertEquals(28, DueDay.displayedDay(30, YearMonth.of(2027, 2)));
        assertEquals(28, DueDay.displayedDay(29, YearMonth.of(2027, 2)));
        assertEquals(29, DueDay.displayedDay(30, YearMonth.of(2028, 2)));
    }

    @Test
    void rejectsDaysOutsideOneToThirtyOne() {
        assertThrows(IllegalArgumentException.class, () -> DueDay.displayedDay(0, YearMonth.of(2027, 2)));
        assertThrows(IllegalArgumentException.class, () -> DueDay.displayedDay(32, YearMonth.of(2027, 1)));
    }
}
