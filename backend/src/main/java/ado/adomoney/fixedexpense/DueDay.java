package ado.adomoney.fixedexpense;

import java.time.YearMonth;

/**
 * Día de vencimiento informativo de un gasto fijo. El valor guardado no cambia:
 * si el mes no tiene ese día, la fecha mostrada es el último día de ese mes.
 */
public final class DueDay {

    private DueDay() {
    }

    public static int displayedDay(int dueDay, YearMonth month) {
        if (dueDay < 1 || dueDay > 31) {
            throw new IllegalArgumentException("El día de vencimiento debe ser un entero de 1 a 31");
        }
        return Math.min(dueDay, month.lengthOfMonth());
    }
}
