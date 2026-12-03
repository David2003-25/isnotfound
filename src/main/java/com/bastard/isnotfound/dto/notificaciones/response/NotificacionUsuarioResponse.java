package com.bastard.isnotfound.dto.notificaciones.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificacionUsuarioResponse(
        UUID id,
        UUID notificacionId,
        String titulo,
        String descripcion,
        String tipo,
        LocalDateTime fechaNotificacion,
        Boolean leida,
        LocalDateTime fechaLectura
) {}
