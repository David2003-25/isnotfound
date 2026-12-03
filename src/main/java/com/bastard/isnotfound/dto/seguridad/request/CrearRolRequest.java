package com.bastard.isnotfound.dto.seguridad.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

public record CrearRolRequest(
    @NotBlank @Size(max = 50) String nombre,
    @NotEmpty Set<UUID> modulosIds
) {}
