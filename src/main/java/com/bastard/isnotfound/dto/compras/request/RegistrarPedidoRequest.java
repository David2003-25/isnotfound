package com.bastard.isnotfound.dto.compras.request;

import com.bastard.isnotfound.model.enums.Moneda;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record RegistrarPedidoRequest(

        @NotNull UUID proveedorId,

        @NotNull Moneda moneda,

        LocalDate fechaEstimada,

        @NotEmpty @Valid List<ItemPedidoRequest> items

) {}