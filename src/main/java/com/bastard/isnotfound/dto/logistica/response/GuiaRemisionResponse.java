package com.bastard.isnotfound.dto.logistica.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record GuiaRemisionResponse(
    UUID id,
    String numeroCompleto,
    UUID serieId,
    Long correlativo,
    UUID ventaId,
    UUID trasladoId,
    UUID almacenOrigenId,
    String motivoTraslado,
    LocalDateTime fechaEmision,
    LocalDate fechaInicioTraslado,
    String modalidadTransporte,
    String direccionPartida,
    String direccionLlegada,
    String destinatarioRuc,
    String destinatarioRazonSocial,
    String observaciones,
    List<DetalleGreResponse> detalles
) {
    public record DetalleGreResponse(
        UUID id,
        UUID detalleVentaId,
        UUID detalleTrasladoId,
        String codigoProducto,
        String nombreProducto,
        String unidadMedida,
        BigDecimal cantidad
    ) {}
}
