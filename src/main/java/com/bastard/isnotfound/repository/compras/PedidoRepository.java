package com.bastard.isnotfound.repository.compras;

import com.bastard.isnotfound.model.compras.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface PedidoRepository extends JpaRepository<Pedido, UUID> {

    List<Pedido> findByProveedorId(UUID proveedorId);

    List<Pedido> findByUsuarioId(UUID usuarioId);

    List<Pedido> findByEstado(String estado);

    List<Pedido> findByFechaRegistroBetween(LocalDateTime inicio, LocalDateTime fin);
}

