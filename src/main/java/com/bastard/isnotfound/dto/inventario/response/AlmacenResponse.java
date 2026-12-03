package com.bastard.isnotfound.dto.inventario.response;

import java.util.UUID;

public record AlmacenResponse(
        UUID id,
        UUID sucursalId,
        String sucursalNombre,
        UUID responsableId,
        String responsableNombreCompleto,
        String codigo,
        String ubicacion,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        Boolean estado
) {}
