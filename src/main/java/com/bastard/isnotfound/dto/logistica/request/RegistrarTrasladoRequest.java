package com.bastard.isnotfound.dto.logistica.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record RegistrarTrasladoRequest(


    @NotNull UUID almacenOrigenId,
    @NotNull UUID almacenDestinoId,
    @NotBlank String modalidadTransporte,
    String transportistaRuc,
    String transportistaRazonSocial,
    String placaVehiculo,
    String conductorDni,
    String conductorNombre,
    String conductorLicencia,
    String observaciones,
    @NotEmpty @Valid List<DetalleTrasladoRequest> detalles
) {
    public record DetalleTrasladoRequest(
        @NotNull UUID productoId,
        @NotNull @DecimalMin("0.001") BigDecimal cantidad
    ) {}
}
