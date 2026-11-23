package com.bastard.isnotfound.dto.seguridad.request;

import java.util.UUID;

import jakarta.validation.constraints.Email;

public record ActualizarUsuarioRequest(
        UUID usuarioId,
        String nombre,
        String apellido,
        UUID sucursalId,
        @Email String correo,
        UUID rolId
) {}
