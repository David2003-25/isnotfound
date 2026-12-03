package com.bastard.isnotfound.dto.catalogo.response;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductoResponse(
        UUID id,
        Integer categoriaId,
        String categoriaNombre,
        Integer unidadMedidaId,
        String unidadMedidaNombre,
        String codigoProducto,
        String nombre,
        BigDecimal pesoUnitario,
        BigDecimal precioUnitarioVenta,
        BigDecimal stockMinimo,
        BigDecimal stockFisico,
        BigDecimal stockReservado,
        BigDecimal stockRevision,
        BigDecimal stockDisponible,
        String fotoUrl,
        Boolean estado
) {}
