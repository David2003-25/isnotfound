package com.bastard.isnotfound.repository.compras;

import com.bastard.isnotfound.model.compras.Compra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CompraRepository extends JpaRepository<Compra, UUID> {

    List<Compra> findByProveedorId(UUID proveedorId);

    List<Compra> findByUsuarioId(UUID usuarioId);

    Optional<Compra> findByPedidoId(UUID pedidoId);

    boolean existsByPedidoId(UUID pedidoId);

    List<Compra> findByFechaRegistroBetween(LocalDateTime inicio, LocalDateTime fin);
}

