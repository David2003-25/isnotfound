package com.bastard.isnotfound.dto.catalogo.response;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductoProveedorResponse(
        UUID id,
        UUID productoId,
        String productoNombre,
        String productoCodigo,
        UUID proveedorId,
        String proveedorRazonSocial,
        String codigoProveedor,
        BigDecimal precioReferencial,
        String moneda,
        Boolean estado
) {}
