package com.bastard.isnotfound.dto.inventario.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CrearAlmacenRequest(
        UUID sucursalId,
        UUID responsableId,
        @NotBlank @Size(max = 10) String codigo,
        @Size(max = 255) String ubicacion,
        @Size(max = 6) String ubigeo,
        @Size(max = 50) String departamento,
        @Size(max = 50) String provincia,
        @Size(max = 50) String distrito
) {}
