package com.bastard.isnotfound.dto.facturacion.response;

import java.math.BigDecimal;
import java.util.UUID;

public record DetalleComprobanteResponse(
    UUID id,
    UUID detalleVentaId,
    UUID detalleReferenciaId,
    String codigoProducto,
    String nombreProducto,
    String unidadMedida,
    BigDecimal cantidad,
    BigDecimal precioUnitario,
    BigDecimal descuento,
    String tipoAfeccion,
    BigDecimal igv,
    BigDecimal total
) {}
