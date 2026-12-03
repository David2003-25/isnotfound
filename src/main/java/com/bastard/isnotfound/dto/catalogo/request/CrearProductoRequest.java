package com.bastard.isnotfound.dto.catalogo.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CrearProductoRequest(
        @NotNull Integer categoriaId,
        @NotNull Integer unidadMedidaId,
        @NotBlank @Size(max = 100) String nombre,
        @NotBlank @Size(max = 8) String codigoProducto,
        @DecimalMin("0.0") @Digits(integer = 15, fraction = 3) BigDecimal pesoUnitario,
        @DecimalMin("0.0") @Digits(integer = 14, fraction = 4) BigDecimal precioUnitarioVenta,
        @DecimalMin("0.0") @Digits(integer = 15, fraction = 3) BigDecimal stockMinimo
) {}
