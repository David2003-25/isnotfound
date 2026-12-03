package com.bastard.isnotfound.dto.catalogo.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ActualizarCategoriaRequest(
        @NotNull Integer id,
        @Size(max = 25) String nombre,
        @Size(max = 255) String descripcion
) {}
