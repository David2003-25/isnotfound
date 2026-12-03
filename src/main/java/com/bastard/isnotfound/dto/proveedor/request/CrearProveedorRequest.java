package com.bastard.isnotfound.dto.proveedor.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearProveedorRequest(
        @NotBlank @Size(max = 20) String tipoDocumento,
        @NotBlank @Size(max = 20) String numeroDocumento,
        @NotBlank @Size(max = 255) String razonSocial,
        @Size(max = 255) String nombreComercial,
        @Email @Size(max = 255) String correoElectronico,
        @Size(max = 20) String telefono,
        @Size(max = 50) String pais,
        @Size(max = 255) String direccion,
        @Size(max = 100) String contacto
) {}
