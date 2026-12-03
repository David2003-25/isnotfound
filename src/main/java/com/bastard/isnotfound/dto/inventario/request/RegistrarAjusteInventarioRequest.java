package com.bastard.isnotfound.dto.inventario.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record RegistrarAjusteInventarioRequest(
        @NotNull UUID almacenId,
        @NotNull UUID productoId,
        @NotBlank @Size(max = 2) String tipo,
        @NotNull @DecimalMin("0.001") @Digits(integer = 15, fraction = 3) BigDecimal cantidad,
        @NotBlank @Size(max = 100) String motivo,
        @Size(max = 255) String descripcion
) {}
