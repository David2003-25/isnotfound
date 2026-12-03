package com.bastard.isnotfound.repository.logistica;

import com.bastard.isnotfound.model.logistica.Devolucion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DevolucionRepository extends JpaRepository<Devolucion, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Devolucion d WHERE d.id = :id")
    Optional<Devolucion> findByIdForUpdate(@Param("id") UUID id);

    List<Devolucion> findByVentaIdOrderByFechaRegistroDesc(UUID ventaId);

    java.util.List<Devolucion> findBySerieSucursalId(java.util.UUID sucursalId);
    java.util.Optional<Devolucion> findByIdAndSerieSucursalId(java.util.UUID id, java.util.UUID sucursalId);
}
