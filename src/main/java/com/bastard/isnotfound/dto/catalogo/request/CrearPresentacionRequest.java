package com.bastard.isnotfound.dto.catalogo.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CrearPresentacionRequest(
        @NotNull UUID productoId,
        @NotBlank @Size(max = 100) String nombre,
        @NotNull @DecimalMin("0.001") BigDecimal cantidadPresentacion
) {}
