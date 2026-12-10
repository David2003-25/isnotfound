package com.bastard.isnotfound.dto.inventario.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ActualizarAlmacenRequest(
        @NotNull UUID id,
        UUID responsableId,
        @Size(max = 255) String ubicacion,
        @Size(max = 6) String ubigeo,
        @Size(max = 50) String departamento,
        @Size(max = 50) String provincia,
        @Size(max = 50) String distrito,
        @Size(max = 8) String codigo
) {}
