package com.bastard.isnotfound.dto.logistica.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record RegistrarGreVentaRequest(
    @NotNull UUID ventaId,
    @NotNull UUID almacenOrigenId,

    @NotBlank String modalidadTransporte,
    String transportistaRuc,
    String transportistaRazonSocial,
    String placaVehiculo,
    String conductorDni,
    String conductorNombre,
    String conductorLicencia,
    String ubigeoLlegada,
    @NotBlank String direccionLlegada,
    String observaciones,
    @NotEmpty @Valid List<DetalleGreRequest> detalles
) {
    public record DetalleGreRequest(
        @NotNull UUID detalleVentaId,
        @NotNull @DecimalMin("0.001") BigDecimal cantidad
    ) {}
}
