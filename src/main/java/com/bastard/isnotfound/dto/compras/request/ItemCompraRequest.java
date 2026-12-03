package com.bastard.isnotfound.dto.compras.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ItemCompraRequest(
        @NotNull UUID productoProveedorId,
        @NotNull @DecimalMin("0.001") @Digits(integer = 15, fraction = 3) BigDecimal cantidad,
        @NotNull @DecimalMin("0.0") @Digits(integer = 14, fraction = 4) BigDecimal precioUnitario,
        @DecimalMin("0.0") @Digits(integer = 16, fraction = 2) BigDecimal descuento,
        @NotEmpty @Valid List<DistribucionAlmacenRequest> distribuciones
) {}
