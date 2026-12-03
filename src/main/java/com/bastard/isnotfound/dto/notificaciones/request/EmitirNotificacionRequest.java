package com.bastard.isnotfound.dto.notificaciones.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record EmitirNotificacionRequest(
        @NotBlank @Size(max = 50) String titulo,
        @Size(max = 255) String descripcion,
        @Size(max = 2) String tipo,
        List<UUID> destinatarioIds
) {}
