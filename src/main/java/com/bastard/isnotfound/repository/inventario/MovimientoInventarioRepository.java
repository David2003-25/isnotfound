package com.bastard.isnotfound.repository.inventario;

import com.bastard.isnotfound.model.inventario.MovimientoInventario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario, UUID> {

    List<MovimientoInventario> findByProductoAlmacenIdOrderByFechaMovimientoDesc(UUID productoAlmacenId);

    @Query("SELECT m FROM MovimientoInventario m WHERE m.productoAlmacen.producto.id = :productoId AND m.productoAlmacen.almacen.id = :almacenId ORDER BY m.fechaMovimiento DESC")
    List<MovimientoInventario> findKardex(@Param("productoId") UUID productoId, @Param("almacenId") UUID almacenId);

    List<MovimientoInventario> findByDocumentoOrigenId(UUID documentoOrigenId);

    List<MovimientoInventario> findByFechaMovimientoBetweenOrderByFechaMovimientoDesc(LocalDateTime inicio, LocalDateTime fin);
}

