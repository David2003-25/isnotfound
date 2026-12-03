package com.bastard.isnotfound.dto.ventas.request;

import com.bastard.isnotfound.model.enums.FormaPago;
import com.bastard.isnotfound.model.enums.Moneda;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record RegistrarVentaRequest(


        @NotNull UUID clienteId,
        UUID proformaId,
        @NotNull Moneda moneda,
        @NotNull FormaPago formaPago,
        @DecimalMin("0.0") @Digits(integer = 16, fraction = 2) BigDecimal otrosCargos,
        @NotEmpty @Valid List<ItemVentaRequest> items
) {}
