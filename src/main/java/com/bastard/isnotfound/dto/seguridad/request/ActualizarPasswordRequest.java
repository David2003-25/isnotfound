package com.bastard.isnotfound.dto.seguridad.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ActualizarPasswordRequest(
        @NotBlank @Size(min = 6, max = 72) String passwordPlano
) {}
