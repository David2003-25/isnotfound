package com.bastard.isnotfound.dto.notificaciones.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificacionResponse(
        UUID id,
        String titulo,
        String descripcion,
        String tipo,
        LocalDateTime fechaNotificacion
) {}
