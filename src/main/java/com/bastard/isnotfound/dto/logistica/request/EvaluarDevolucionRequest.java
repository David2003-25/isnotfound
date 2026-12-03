package com.bastard.isnotfound.dto.logistica.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record EvaluarDevolucionRequest(
    @NotEmpty @Valid List<DetalleEvaluacionRequest> detalles
) {
    public record DetalleEvaluacionRequest(
        @NotNull UUID detalleDevolucionId,
        @NotNull @DecimalMin("0.0") BigDecimal cantidadApta,
        @NotNull @DecimalMin("0.0") BigDecimal cantidadBaja,
        String observacion
    ) {}
}
