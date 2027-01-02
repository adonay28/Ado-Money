package ado.adomoney.fixedexpense;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record ReorderFixedExpensesRequest(
        @NotNull(message = "El orden es obligatorio")
        @NotEmpty(message = "El orden debe incluir los gastos fijos")
        List<String> ids) {
}
