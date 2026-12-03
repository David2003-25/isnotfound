package com.bastard.isnotfound.repository.ventas;

import com.bastard.isnotfound.model.ventas.Venta;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VentaRepository extends JpaRepository<Venta, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Venta v WHERE v.id = :id")
    Optional<Venta> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT v FROM Venta v WHERE v.serie.serie = :serie AND v.serie.tipoDocumento = 'VENTA' AND v.correlativo = :correlativo")
    Optional<Venta> findBySerieYCorrelativo(@Param("serie") String serie, @Param("correlativo") Long correlativo);

    List<Venta> findByClienteId(UUID clienteId);

    Optional<Venta> findByProformaId(UUID proformaId);

    boolean existsByProformaId(UUID proformaId);

    List<Venta> findByUsuarioId(UUID usuarioId);

    List<Venta> findByFechaVentaBetween(LocalDateTime inicio, LocalDateTime fin);

    java.util.List<Venta> findBySerieSucursalId(java.util.UUID sucursalId);
    java.util.Optional<Venta> findByIdAndSerieSucursalId(java.util.UUID id, java.util.UUID sucursalId);
}
