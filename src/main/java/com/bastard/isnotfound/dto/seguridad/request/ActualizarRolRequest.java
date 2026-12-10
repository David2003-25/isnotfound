package com.bastard.isnotfound.dto.seguridad.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Collection;
import java.util.UUID;

public record ActualizarRolRequest(
    @NotNull UUID id,
    @NotBlank @Size(max = 50) String nombre,
    @NotEmpty Collection<@NotNull UUID> modulosIds
) {}
