package com.bastard.isnotfound.dto.ventas.response;

import java.math.BigDecimal;
import java.util.UUID;

public record DetalleVentaResponse(
        UUID id,
        UUID productoId,
        String productoCodigo,
        String productoNombre,
        String unidadBase,
        BigDecimal cantidad,
        BigDecimal cantidadDespachada,
        BigDecimal cantidadCancelada,
        BigDecimal cantidadPendiente,
        BigDecimal cantidadDevuelta,
        BigDecimal cantidadDevolvible,
        BigDecimal entregaNeta,
        BigDecimal precioUnitario,
        BigDecimal descuento,
        String tipoAfeccion,
        BigDecimal igv,
        BigDecimal total
) {}
