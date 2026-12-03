package com.bastard.isnotfound.dto.compras.request;

import com.bastard.isnotfound.model.enums.Moneda;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record RegistrarPedidoRequest(

        @NotNull UUID proveedorId,
        @NotNull Moneda moneda,
        LocalDate fechaEstimada,
        @NotNull @DecimalMin("0.0") BigDecimal tasaImpuesto,
        @DecimalMin("0.0") @Digits(integer = 16, fraction = 2) BigDecimal otrosCargos,
        @NotEmpty @Valid List<ItemPedidoRequest> items
) {}
