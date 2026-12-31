package ado.adomoney.fixedexpense;

import ado.adomoney.movement.MovementCurrency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateFixedExpenseRequest(
        @NotBlank(message = "La descripción es obligatoria")
        String description,

        @NotNull(message = "El importe es obligatorio")
        @DecimalMin(value = "0.0", inclusive = false, message = "El importe debe ser mayor que cero")
        BigDecimal originalAmount,

        @NotNull(message = "La moneda es obligatoria")
        MovementCurrency currency,

        String categoryId) {
}
