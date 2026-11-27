package ado.adomoney.debt;

import ado.adomoney.movement.MovementCurrency;

import java.math.BigDecimal;

public record DebtResponse(
        Long id,
        String description,
        BigDecimal originalAmount,
        MovementCurrency currency,
        BigDecimal exchangeRateCopPerUsd,
        BigDecimal amountCop) {
}
