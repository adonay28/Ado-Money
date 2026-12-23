package ado.adomoney.period;

import java.time.LocalDate;

public record PeriodResponse(String id, LocalDate startDate, LocalDate endDate) {
}
