package com.bastard.isnotfound.dto.seguridad.response;

import com.bastard.isnotfound.model.seguridad.Modulo;

import java.util.Set;
import java.util.UUID;

public record RolDetalleResponse(
    UUID id,
    String nombre,
    Set<Modulo> modulos
) {}
