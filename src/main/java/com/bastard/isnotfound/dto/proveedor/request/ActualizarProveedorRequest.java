package com.bastard.isnotfound.dto.proveedor.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ActualizarProveedorRequest(
        @NotNull UUID id,
        @Size(max = 255) String razonSocial,
        @Size(max = 255) String nombreComercial,
        @Email @Size(max = 255) String correoElectronico,
        @Size(max = 20) String telefono,
        @Size(max = 50) String pais,
        @Size(max = 255) String direccion,
        @Size(max = 100) String contacto,
        @Size(max = 25) String numeroDocumento
) {}
