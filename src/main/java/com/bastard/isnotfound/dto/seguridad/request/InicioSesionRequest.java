package com.bastard.isnotfound.dto.seguridad.request;

import jakarta.validation.constraints.NotBlank;

public record InicioSesionRequest(
    @NotBlank String correo,
    @NotBlank String passwordPlano,
    @NotBlank String ip,
    @NotBlank String agent
) {}
