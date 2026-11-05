package com.bastard.isnotfound.repository.auditoria;

import com.bastard.isnotfound.model.auditoria.AuditoriaEvento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface AuditoriaEventoRepository extends JpaRepository<AuditoriaEvento, UUID> {

    List<AuditoriaEvento> findByUsuarioIdOrderByFechaDesc(UUID usuarioId);

    List<AuditoriaEvento> findByModuloOrderByFechaDesc(String modulo);

    List<AuditoriaEvento> findByEntidadAndEntidadIdOrderByFechaDesc(String entidad, String entidadId);

    List<AuditoriaEvento> findByFechaBetweenOrderByFechaDesc(LocalDateTime inicio, LocalDateTime fin);
}

