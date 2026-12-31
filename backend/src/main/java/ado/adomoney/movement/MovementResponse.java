package ado.adomoney.movement;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MovementResponse(
        String id,
        MovementType type,
        LocalDate date,
        String description,
        BigDecimal originalAmount,
        MovementCurrency currency,
        BigDecimal exchangeRateCop,
        BigDecimal amountCop,
        String periodId,
        String fixedExpenseId,
        String categoryId) {

    public static MovementResponse from(Movement movement) {
        return new MovementResponse(
                movement.getId(),
                movement.getType(),
                movement.getDate(),
                movement.getDescription(),
                movement.getOriginalAmount(),
                movement.getCurrency(),
                movement.getExchangeRateCop(),
                movement.getAmountCop(),
                movement.getPeriodId(),
                movement.getFixedExpenseId(),
                movement.getCategoryId());
    }
}
