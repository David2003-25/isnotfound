package com.bastard.isnotfound.dto.seguridad.response;

import java.time.Instant;
import java.util.UUID;

public record SesionResponse(
        UUID id,
        UUID usuarioId,
        Instant fechaInicio,
        Instant fechaVencimiento,
        String ip,
        String userAgent,
        Boolean revocado
) {}
