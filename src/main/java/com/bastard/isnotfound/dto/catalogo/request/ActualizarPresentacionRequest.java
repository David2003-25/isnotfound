package com.bastard.isnotfound.dto.catalogo.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record ActualizarPresentacionRequest(
        @NotNull UUID id,
        @Size(min = 1, max = 100) String nombre,
        @DecimalMin("0.001") @Digits(integer = 7, fraction = 3) BigDecimal cantidadPresentacion
) {}
