package ado.adomoney.fixedexpense;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ApplyFixedExpenseRequest(
        @NotNull(message = "La quincena es obligatoria")
        Long periodId,

        @DecimalMin(value = "0.0", inclusive = false, message = "La tasa debe ser mayor que cero")
        BigDecimal exchangeRateCopPerUsd) {
}
