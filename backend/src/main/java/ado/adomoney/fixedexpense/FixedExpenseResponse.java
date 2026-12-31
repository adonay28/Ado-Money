package ado.adomoney.fixedexpense;

import ado.adomoney.movement.MovementCurrency;

import java.math.BigDecimal;

public record FixedExpenseResponse(
        Long id,
        String description,
        BigDecimal originalAmount,
        MovementCurrency currency,
        Long categoryId) {
}
