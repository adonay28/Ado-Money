package ado.adomoney.period;

import java.time.LocalDate;

public record PeriodResponse(Long id, LocalDate startDate, LocalDate endDate) {
}
