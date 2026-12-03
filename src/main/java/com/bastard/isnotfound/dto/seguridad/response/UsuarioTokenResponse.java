package com.bastard.isnotfound.dto.seguridad.response;

import java.util.Set;
import java.util.UUID;

import com.bastard.isnotfound.model.seguridad.Modulo;

public record UsuarioTokenResponse(
    UUID id,
    String nombre,
    String apellido,
    UUID sucursalId,
    String sucursalNombre,
    RolResponse rol,
    Set<Modulo> modulos
) {}
