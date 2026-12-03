package com.bastard.isnotfound.dto.proveedor.response;

import java.util.UUID;

public record ProveedorResponse(
        UUID id,
        String tipoDocumento,
        String numeroDocumento,
        String razonSocial,
        String nombreComercial,
        String correoElectronico,
        String telefono,
        String pais,
        String direccion,
        String contacto,
        Boolean estado
) {}
