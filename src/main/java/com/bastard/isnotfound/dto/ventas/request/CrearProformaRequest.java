package com.bastard.isnotfound.dto.ventas.request;

import com.bastard.isnotfound.model.enums.Moneda;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CrearProformaRequest(

        @NotNull UUID clienteId,

        @NotNull Moneda moneda,

        LocalDate fechaVencimiento,

        String observaciones,

        @NotEmpty @Valid List<ItemProformaRequest> items

) {}