package com.bastard.isnotfound.repository.ventas;

import com.bastard.isnotfound.model.enums.EstadoProforma;
import com.bastard.isnotfound.model.ventas.Proforma;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProformaRepository extends JpaRepository<Proforma, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Proforma p WHERE p.id = :id")
    Optional<Proforma> findByIdForUpdate(@Param("id") UUID id);

    List<Proforma> findByClienteId(UUID clienteId);

    List<Proforma> findByUsuarioId(UUID usuarioId);

    List<Proforma> findByEstado(EstadoProforma estado);

    List<Proforma> findByFechaProformaBetween(LocalDate inicio, LocalDate fin);

    java.util.List<Proforma> findBySerieSucursalId(java.util.UUID sucursalId);
    java.util.Optional<Proforma> findByIdAndSerieSucursalId(java.util.UUID id, java.util.UUID sucursalId);
}
