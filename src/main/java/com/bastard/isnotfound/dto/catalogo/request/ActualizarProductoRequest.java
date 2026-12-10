package com.bastard.isnotfound.dto.catalogo.request;

import com.bastard.isnotfound.model.enums.TipoAfectacionIgv;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record ActualizarProductoRequest(

        @NotNull UUID id,

        Integer categoriaId,

        Integer unidadMedidaId,

        @Size(max = 100) String nombre,

        @DecimalMin("0.0") @Digits(integer = 15, fraction = 3) BigDecimal pesoUnitario,

        @DecimalMin("0.0") @Digits(integer = 14, fraction = 4) BigDecimal precioUnitarioVenta,

        TipoAfectacionIgv tipoAfectacionIgv,

        @DecimalMin("0.0") @Digits(integer = 15, fraction = 3) BigDecimal stockMinimo,

        @Size(max = 8) String codigoProducto

) {
}
