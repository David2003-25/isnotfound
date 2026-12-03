package com.bastard.isnotfound.dto.ventas.response;

import java.math.BigDecimal;
import java.util.UUID;

public record DetalleProformaResponse(
        UUID id,
        UUID productoId,
        String productoCodigo,
        String productoNombre,
        String unidadBase,
        BigDecimal cantidad,
        BigDecimal precioUnitario,
        BigDecimal descuento,
        String tipoAfeccion,
        BigDecimal igv,
        BigDecimal total
) {}
