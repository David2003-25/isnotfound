package com.bastard.isnotfound.repository.auditoria;

import com.bastard.isnotfound.model.auditoria.AuditoriaEvento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface AuditoriaEventoRepository extends JpaRepository<AuditoriaEvento, UUID>, JpaSpecificationExecutor<AuditoriaEvento> {

    static Specification<AuditoriaEvento> deEmpresa(UUID empresaId) {
        return (root, query, cb) -> cb.equal(root.get("sucursal").get("empresa").get("id"), empresaId);
    }

    List<AuditoriaEvento> findByUsuarioIdOrderByFechaDesc(UUID usuarioId);

    List<AuditoriaEvento> findByModuloOrderByFechaDesc(String modulo);

    List<AuditoriaEvento> findByEntidadAndEntidadIdOrderByFechaDesc(String entidad, String entidadId);

    List<AuditoriaEvento> findByFechaBetweenOrderByFechaDesc(LocalDateTime inicio, LocalDateTime fin);
}

