package com.bastard.isnotfound.repository.catalogo;

import com.bastard.isnotfound.model.catalogo.ProductoProveedor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductoProveedorRepository extends JpaRepository<ProductoProveedor, UUID> {

    List<ProductoProveedor> findByProductoId(UUID productoId);

    List<ProductoProveedor> findByProveedorId(UUID proveedorId);

    Optional<ProductoProveedor> findByProductoIdAndProveedorId(UUID productoId, UUID proveedorId);

    boolean existsByProductoIdAndProveedorId(UUID productoId, UUID proveedorId);
}

