package com.bastard.isnotfound.repository.notificaciones;

import com.bastard.isnotfound.model.notificaciones.NotificacionUsuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificacionUsuarioRepository extends JpaRepository<NotificacionUsuario, UUID> {

    List<NotificacionUsuario> findByUsuarioId(UUID usuarioId);

    List<NotificacionUsuario> findByUsuarioIdAndLeida(UUID usuarioId, Boolean leida);

    Optional<NotificacionUsuario> findByNotificacionIdAndUsuarioId(UUID notificacionId, UUID usuarioId);

    Optional<NotificacionUsuario> findByIdAndUsuarioId(UUID id, UUID usuarioId);

    boolean existsByNotificacionIdAndUsuarioId(UUID notificacionId, UUID usuarioId);
}

