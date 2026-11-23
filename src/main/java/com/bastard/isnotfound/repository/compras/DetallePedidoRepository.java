package com.bastard.isnotfound.repository.compras;

import com.bastard.isnotfound.model.compras.DetallePedido;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DetallePedidoRepository extends JpaRepository<DetallePedido, UUID> {

    List<DetallePedido> findByPedidoId(UUID pedidoId);
}

