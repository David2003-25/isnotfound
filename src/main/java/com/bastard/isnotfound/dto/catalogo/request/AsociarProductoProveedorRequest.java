package com.bastard.isnotfound.dto.catalogo.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record AsociarProductoProveedorRequest(
        @NotNull UUID productoId,
        @NotNull UUID proveedorId,
        @Size(max = 50) String codigoProveedor,
        @DecimalMin("0.0") BigDecimal precioReferencial,
        @Size(max = 3) String moneda
) {}
