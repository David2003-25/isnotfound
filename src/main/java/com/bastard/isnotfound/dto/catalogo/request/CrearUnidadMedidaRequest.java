package com.bastard.isnotfound.dto.catalogo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearUnidadMedidaRequest(
        @NotBlank @Size(max = 50) String nombre,
        @NotBlank @Size(max = 10) String codigo
) {}
