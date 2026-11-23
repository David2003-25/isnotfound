package com.bastard.isnotfound.dto.seguridad.request;

import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CrearUsuarioRequest(
        @NotNull  UUID sucursalId,
        @NotBlank String nombre,
        @NotBlank String apellido,
        @NotBlank @Email String correo,
        @NotBlank String passwordPlana,
        @NotNull  UUID rolId
) {}
