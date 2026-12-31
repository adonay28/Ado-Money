package ado.adomoney.debt;

import ado.adomoney.movement.MovementCurrency;

import java.math.BigDecimal;

public record DebtResponse(
        String id,
        String description,
        BigDecimal originalAmount,
        MovementCurrency currency,
        BigDecimal exchangeRateCop,
        BigDecimal amountCop) {
}
