package com.bastard.isnotfound.dto.seguridad.response;

import java.util.UUID;

public record UsuarioResponse(
        UUID id,
        UUID sucursalId,
        String sucursalNombre,
        String nombre,
        String apellido,
        String correo,
        UUID rolId,
        String rolNombre,
        Boolean estado
) {}
