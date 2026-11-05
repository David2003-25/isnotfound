package com.bastard.isnotfound.repository.ventas;

import com.bastard.isnotfound.model.ventas.Venta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VentaRepository extends JpaRepository<Venta, UUID> {

    Optional<Venta> findByNumeroVenta(String numeroVenta);

    boolean existsByNumeroVenta(String numeroVenta);

    List<Venta> findByClienteId(UUID clienteId);

    Optional<Venta> findByProformaId(UUID proformaId);

    List<Venta> findByUsuarioId(UUID usuarioId);

    List<Venta> findByEstado(String estado);

    List<Venta> findByFechaVentaBetween(LocalDateTime inicio, LocalDateTime fin);
}

