package com.bastard.isnotfound.dto.facturacion.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record EmitirNotaRequest(
    @NotNull UUID facturaId,

    @NotBlank String motivo,
    String observaciones,
    UUID devolucionId,
    @DecimalMin("0.0") BigDecimal otrosCargos,
    @Valid List<DetalleNotaRequest> detalles
) {
    public record DetalleNotaRequest(
        UUID detalleFacturaId,
        @DecimalMin("0.001") BigDecimal cantidad,
        @DecimalMin("0.0") BigDecimal montoAjuste,
        String descripcionConcepto
    ) {}
}
