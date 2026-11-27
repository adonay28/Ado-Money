package ado.adomoney.movement;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MovementResponse(
        Long id,
        MovementType type,
        LocalDate date,
        String description,
        BigDecimal originalAmount,
        MovementCurrency currency,
        BigDecimal exchangeRateCopPerUsd,
        BigDecimal amountCop,
        Long periodId,
        Long fixedExpenseId) {
}
