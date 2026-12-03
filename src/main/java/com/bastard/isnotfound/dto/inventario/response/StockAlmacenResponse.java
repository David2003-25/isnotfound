package com.bastard.isnotfound.dto.inventario.response;

import java.math.BigDecimal;
import java.util.UUID;

public record StockAlmacenResponse(
        UUID id,
        UUID almacenId,
        String almacenCodigo,
        UUID productoId,
        String productoCodigo,
        String productoNombre,
        BigDecimal stockFisico,
        BigDecimal stockRevision
) {}
