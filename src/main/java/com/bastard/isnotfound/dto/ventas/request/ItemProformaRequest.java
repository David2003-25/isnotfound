package com.bastard.isnotfound.dto.ventas.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record ItemProformaRequest(
        @NotNull UUID productoId,
        @NotNull @DecimalMin("0.001") @Digits(integer = 15, fraction = 3) BigDecimal cantidad,
        @NotNull @DecimalMin("0.0") @Digits(integer = 14, fraction = 4) BigDecimal precioUnitario,
        @DecimalMin("0.0") @Digits(integer = 16, fraction = 2) BigDecimal descuento,
        @NotBlank String tipoAfeccion
) {}
