package com.bastard.isnotfound.repository.notificaciones;

import com.bastard.isnotfound.model.notificaciones.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface NotificacionRepository extends JpaRepository<Notificacion, UUID> {

    List<Notificacion> findByTipo(String tipo);

    List<Notificacion> findByFechaNotificacionBetweenOrderByFechaNotificacionDesc(LocalDateTime inicio, LocalDateTime fin);
}

