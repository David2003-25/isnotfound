package com.bastard.isnotfound.repository.compras;

import com.bastard.isnotfound.model.compras.DetalleCompra;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DetalleCompraRepository extends JpaRepository<DetalleCompra, UUID> {

    List<DetalleCompra> findByCompraId(UUID compraId);
}

