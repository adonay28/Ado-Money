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

        LocalDate date,

        @NotBlank(message = "La descripción es obligatoria")
        String description,

        @NotNull(message = "El importe es obligatorio")
        @DecimalMin(value = "0.0", inclusive = false, message = "El importe debe ser mayor que cero")
        BigDecimal originalAmount,

        @NotNull(message = "La moneda es obligatoria")
        MovementCurrency currency,

        @DecimalMin(value = "0.0", inclusive = false, message = "La tasa debe ser mayor que cero")
        BigDecimal exchangeRateCop,

        String periodId,

        String categoryId) {

    @JsonIgnore
    @AssertTrue(message = "La tasa COP es obligatoria para movimientos en moneda extranjera")
    public boolean isExchangeRateValidForCurrency() {
        return currency == null
                || !currency.requiresCopRate()
                || (exchangeRateCop != null && exchangeRateCop.compareTo(BigDecimal.ZERO) > 0);
    }
}
