package com.bastard.isnotfound.repository.logistica;

import com.bastard.isnotfound.model.logistica.GuiaRemision;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GuiaRemisionRepository extends JpaRepository<GuiaRemision, UUID> {
    List<GuiaRemision> findByVentaIdOrderByFechaEmisionDesc(UUID ventaId);
    List<GuiaRemision> findByVentaIsNotNullOrderByFechaEmisionDesc();
    Optional<GuiaRemision> findByTrasladoId(UUID trasladoId);

    java.util.List<GuiaRemision> findBySerieSucursalId(java.util.UUID sucursalId);
    java.util.Optional<GuiaRemision> findByIdAndSerieSucursalId(java.util.UUID id, java.util.UUID sucursalId);
}
