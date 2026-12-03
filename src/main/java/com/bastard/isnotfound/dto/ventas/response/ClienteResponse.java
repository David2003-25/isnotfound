package com.bastard.isnotfound.dto.ventas.response;

import java.util.UUID;

public record ClienteResponse(
        UUID id,
        String ruc,
        String razonSocial,
        String correoElectronico,
        String telefono,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        String direccion,
        Boolean estado
) {}
