package com.bastard.isnotfound.dto.ventas.request;

import com.bastard.isnotfound.model.enums.FormaPago;
import com.bastard.isnotfound.model.enums.Moneda;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record RegistrarVentaRequest(

        @NotNull UUID clienteId,

        UUID proformaId,

        @NotNull Moneda moneda,

        @NotNull FormaPago formaPago,

        @NotEmpty @Valid List<ItemVentaRequest> items

) {}