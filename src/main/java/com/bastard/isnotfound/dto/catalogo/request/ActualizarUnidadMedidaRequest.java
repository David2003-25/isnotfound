package com.bastard.isnotfound.dto.catalogo.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ActualizarUnidadMedidaRequest(
        @NotNull Integer id,
        @Size(max = 50) String nombre,
        @Size(max = 10) String codigo
) {}
