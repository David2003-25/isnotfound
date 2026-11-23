package com.bastard.isnotfound.repository.catalogo;

import com.bastard.isnotfound.model.catalogo.ProductoPresentacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductoPresentacionRepository extends JpaRepository<ProductoPresentacion, UUID> {

    List<ProductoPresentacion> findByProductoId(UUID productoId);

    List<ProductoPresentacion> findByProductoIdAndEstadoTrue(UUID productoId);

    Optional<ProductoPresentacion> findByProductoIdAndNombre(UUID productoId, String nombre);

    boolean existsByProductoIdAndNombre(UUID productoId, String nombre);
}

