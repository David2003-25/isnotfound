package com.bastard.isnotfound.dto.empresa.response;

import java.util.UUID;

public record SucursalResponse(
        UUID id,
        UUID empresaId,
        String empresaNombre,
        String codigoEstablecimiento,
        String nombre,
        String direccion,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        String telefono,
        String email,
        Boolean estado
) {}
