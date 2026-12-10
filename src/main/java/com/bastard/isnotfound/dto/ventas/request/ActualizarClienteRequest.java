package com.bastard.isnotfound.dto.ventas.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ActualizarClienteRequest(
        @NotNull UUID id,
        @Size(max = 255) String razonSocial,
        @Email @Size(max = 255) String correoElectronico,
        @Size(max = 20) String telefono,
        @Size(max = 6) String ubigeo,
        @Size(max = 50) String departamento,
        @Size(max = 50) String provincia,
        @Size(max = 50) String distrito,
        @Size(max = 255) String direccion,
        @Size(max = 11) String ruc
) {}
