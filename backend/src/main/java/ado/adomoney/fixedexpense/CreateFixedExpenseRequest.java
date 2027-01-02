package ado.adomoney.fixedexpense;

import ado.adomoney.movement.MovementCurrency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;

public record CreateFixedExpenseRequest(
        @NotBlank(message = "La descripción es obligatoria")
        String description,

        @NotNull(message = "El importe es obligatorio")
        @DecimalMin(value = "0.0", inclusive = false, message = "El importe debe ser mayor que cero")
        BigDecimal originalAmount,

        @NotNull(message = "La moneda es obligatoria")
        MovementCurrency currency,

        String categoryId,

        @JsonDeserialize(using = StrictDueDayDeserializer.class)
        @Min(value = 1, message = "El día de vencimiento debe ser un entero de 1 a 31")
        @Max(value = 31, message = "El día de vencimiento debe ser un entero de 1 a 31")
        Integer dueDay,

        FixedExpenseIcon icon) {
}
