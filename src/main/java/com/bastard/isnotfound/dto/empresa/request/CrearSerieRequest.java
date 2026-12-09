package com.bastard.isnotfound.dto.empresa.request;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

public record CrearSerieRequest(
        UUID sucursalId,
        @NotBlank String tipoDocumento,
        @NotBlank String serie,
        Long correlativoInicial
) {}
