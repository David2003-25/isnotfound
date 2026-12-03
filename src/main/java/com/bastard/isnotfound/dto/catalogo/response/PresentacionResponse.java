package com.bastard.isnotfound.dto.catalogo.response;

import java.math.BigDecimal;
import java.util.UUID;

public record PresentacionResponse(
        UUID id,
        UUID productoId,
        String nombre,
        BigDecimal cantidadPresentacion,
        Boolean estado
) {}
