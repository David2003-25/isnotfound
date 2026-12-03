package com.bastard.isnotfound.dto.logistica.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record DevolucionResponse(
    UUID id,
    String numeroCompleto,
    UUID ventaId,
    UUID almacenId,
    String almacenCodigo,
    LocalDateTime fechaRegistro,
    String motivo,
    String observaciones,
    String estadoEvaluacion,
    List<DetalleDevolucionResponse> detalles
) {
    public record DetalleDevolucionResponse(
        UUID id,
        UUID detalleVentaId,
        String codigoProducto,
        String nombreProducto,
        BigDecimal cantidadRecibida,
        BigDecimal cantidadApta,
        BigDecimal cantidadBaja,
        LocalDateTime fechaEvaluacion,
        String observacionEvaluacion
    ) {}
}
