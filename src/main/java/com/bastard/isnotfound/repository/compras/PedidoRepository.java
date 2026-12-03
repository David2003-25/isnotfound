package com.bastard.isnotfound.repository.compras;

import com.bastard.isnotfound.model.compras.Pedido;
import com.bastard.isnotfound.model.enums.EstadoPedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PedidoRepository extends JpaRepository<Pedido, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Pedido p WHERE p.id = :id")
    Optional<Pedido> findByIdForUpdate(@Param("id") UUID id);

    List<Pedido> findByProveedorId(UUID proveedorId);

    List<Pedido> findByUsuarioId(UUID usuarioId);

    List<Pedido> findByEstado(EstadoPedido estado);

    List<Pedido> findByFechaRegistroBetween(LocalDateTime inicio, LocalDateTime fin);

    java.util.List<Pedido> findBySerieSucursalId(java.util.UUID sucursalId);
    java.util.Optional<Pedido> findByIdAndSerieSucursalId(java.util.UUID id, java.util.UUID sucursalId);
}
