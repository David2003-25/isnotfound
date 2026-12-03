package com.bastard.isnotfound.dto.logistica.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record RegistrarDevolucionRequest(
    @NotNull UUID ventaId,
    @NotNull UUID almacenId,

    @NotBlank String motivo,
    String observaciones,
    @NotEmpty @Valid List<DetalleDevolucionRequest> detalles
) {
    public record DetalleDevolucionRequest(
        @NotNull UUID detalleVentaId,
        @NotNull @DecimalMin("0.001") BigDecimal cantidad
    ) {}
}
