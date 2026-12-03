package com.bastard.isnotfound.dto.logistica.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record TrasladoResponse(
    UUID id,
    String numeroCompleto,
    UUID almacenOrigenId,
    String almacenOrigenCodigo,
    UUID almacenDestinoId,
    String almacenDestinoCodigo,
    LocalDateTime fechaRegistro,
    String observaciones,
    GuiaRemisionResponse guiaRemision,
    List<DetalleTrasladoResponse> detalles
) {
    public record DetalleTrasladoResponse(
        UUID id,
        UUID productoId,
        String codigoProducto,
        String nombreProducto,
        BigDecimal cantidad
    ) {}
}
