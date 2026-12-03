package com.bastard.isnotfound.dto.catalogo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearCategoriaRequest(
        @NotBlank @Size(max = 25) String nombre,
        @Size(max = 255) String descripcion
) {}
