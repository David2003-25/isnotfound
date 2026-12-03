package com.bastard.isnotfound.dto.compras.response;

import java.math.BigDecimal;
import java.util.UUID;

public record DetalleCompraResponse(
        UUID id,
        UUID productoProveedorId,
        UUID productoId,
        String codigoProducto,
        String productoNombre,
        String unidadBase,
        BigDecimal cantidad,
        BigDecimal precioUnitario,
        BigDecimal descuento,
        BigDecimal total
) {}
