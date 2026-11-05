package com.bastard.isnotfound.repository.inventario;

import com.bastard.isnotfound.model.inventario.ProductoAlmacen;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductoAlmacenRepository extends JpaRepository<ProductoAlmacen, UUID> {

    Optional<ProductoAlmacen> findByAlmacenIdAndProductoId(UUID almacenId, UUID productoId);

    List<ProductoAlmacen> findByAlmacenId(UUID almacenId);

    List<ProductoAlmacen> findByProductoId(UUID productoId);

    boolean existsByAlmacenIdAndProductoId(UUID almacenId, UUID productoId);
}

