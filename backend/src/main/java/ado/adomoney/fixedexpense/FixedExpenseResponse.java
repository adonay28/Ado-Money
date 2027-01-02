package ado.adomoney.fixedexpense;

import ado.adomoney.movement.MovementCurrency;

import java.math.BigDecimal;

public record FixedExpenseResponse(
        String id,
        String description,
        BigDecimal originalAmount,
        MovementCurrency currency,
        String categoryId,
        Integer dueDay,
        FixedExpenseIcon icon,
        int sortOrder) {
}
