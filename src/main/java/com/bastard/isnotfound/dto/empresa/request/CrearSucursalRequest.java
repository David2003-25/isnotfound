package com.bastard.isnotfound.dto.empresa.request;

import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CrearSucursalRequest(
        @NotNull UUID empresaId,
        @NotBlank String codigoEstablecimiento,
        @NotBlank String nombre,
        String direccion,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        String telefono,
        @Email String email
) {}
