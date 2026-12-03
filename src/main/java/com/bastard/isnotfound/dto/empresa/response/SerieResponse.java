package com.bastard.isnotfound.dto.empresa.response;

import java.util.UUID;

public record SerieResponse(
        UUID id,
        UUID sucursalId,
        String sucursalNombre,
        String tipoDocumento,
        String serie,
        Long ultimoCorrelativo,
        Boolean estado
) {}
