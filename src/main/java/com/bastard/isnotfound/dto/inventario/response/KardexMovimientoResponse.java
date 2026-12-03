package com.bastard.isnotfound.dto.inventario.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record KardexMovimientoResponse(
        UUID id,
        UUID productoAlmacenId,
        UUID almacenId,
        String almacenCodigo,
        UUID productoId,
        String productoNombre,
        String usuarioNombre,
        LocalDateTime fechaMovimiento,
        String tipo,
        String origenTipo,
        UUID documentoOrigenId,
        BigDecimal stockInicial,
        BigDecimal cantidad,
        BigDecimal stockResultante,
        String descripcion
) {}
