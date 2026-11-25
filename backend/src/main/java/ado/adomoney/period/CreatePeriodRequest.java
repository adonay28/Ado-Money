package ado.adomoney.period;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreatePeriodRequest(
        @NotNull(message = "La fecha de inicio es obligatoria")
        LocalDate startDate) {
}
