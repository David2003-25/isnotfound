package com.bastard.isnotfound.dto.empresa.request;

import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ActualizarSucursalRequest(
        @NotNull UUID id,
        String nombre,
        String direccion,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        String telefono,
        @Email String email,
        @Size(max = 12) String codigoEstablecimiento
) {}
