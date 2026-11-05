package com.bastard.isnotfound.repository.notificaciones;

import com.bastard.isnotfound.model.notificaciones.NotificacionUsuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificacionUsuarioRepository extends JpaRepository<NotificacionUsuario, UUID> {

    List<NotificacionUsuario> findByUsuarioId(UUID usuarioId);

    List<NotificacionUsuario> findByUsuarioIdAndLeida(UUID usuarioId, Boolean leida);

    Optional<NotificacionUsuario> findByNotificacionIdAndUsuarioId(UUID notificacionId, UUID usuarioId);

    boolean existsByNotificacionIdAndUsuarioId(UUID notificacionId, UUID usuarioId);
}

