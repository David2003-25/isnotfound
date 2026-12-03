package com.bastard.isnotfound.dto.ventas.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearClienteRequest(
        @NotBlank @Size(max = 11) String ruc,
        @NotBlank @Size(max = 255) String razonSocial,
        @Email @Size(max = 255) String correoElectronico,
        @Size(max = 20) String telefono,
        @Size(max = 6) String ubigeo,
        @Size(max = 50) String departamento,
        @Size(max = 50) String provincia,
        @Size(max = 50) String distrito,
        @Size(max = 255) String direccion
) {}
