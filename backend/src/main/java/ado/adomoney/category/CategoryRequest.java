package ado.adomoney.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 40, message = "El nombre no puede superar 40 caracteres")
        String name,

        @NotNull(message = "El icono es obligatorio")
        CategoryIcon icon) {
}
