package com.bastard.isnotfound.dto.ventas.response;

import com.bastard.isnotfound.model.enums.EstadoDespacho;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record VentaLogisticaResponse(
        UUID id,
        String numeroCompleto,
        UUID clienteId,
        String clienteRuc,
        String clienteRazonSocial,
        String clienteDireccion,
        String clienteUbigeo,
        LocalDateTime fechaVenta,
        EstadoDespacho estado,
        List<DetalleVentaLogisticaResponse> detalles
) {
    public record DetalleVentaLogisticaResponse(
            UUID detalleVentaId,
            UUID productoId,
            String codigoProducto,
            String nombreProducto,
            String unidadBase,
            BigDecimal vendido,
            BigDecimal despachado,
            BigDecimal cancelado,
            BigDecimal pendiente,
            BigDecimal devuelto,
            BigDecimal devolvible
    ) {}
}
