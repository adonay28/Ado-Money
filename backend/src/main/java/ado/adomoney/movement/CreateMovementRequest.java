package ado.adomoney.movement;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateMovementRequest(
        @NotNull(message = "El tipo de movimiento es obligatorio")
        MovementType type,

        @NotNull(message = "La fecha es obligatoria")
        LocalDate date,

        @NotBlank(message = "La descripción es obligatoria")
        String description,

        @NotNull(message = "El importe es obligatorio")
        @DecimalMin(value = "0.0", inclusive = false, message = "El importe debe ser mayor que cero")
        BigDecimal originalAmount,

        @NotNull(message = "La moneda es obligatoria")
        MovementCurrency currency,

        @DecimalMin(value = "0.0", inclusive = false, message = "La tasa debe ser mayor que cero")
        BigDecimal exchangeRateCopPerUsd) {

    @JsonIgnore
    @AssertTrue(message = "La tasa COP por USD es obligatoria para movimientos en USD")
    public boolean isExchangeRateValidForCurrency() {
        return currency != MovementCurrency.USD
                || (exchangeRateCopPerUsd != null && exchangeRateCopPerUsd.compareTo(BigDecimal.ZERO) > 0);
    }
}
