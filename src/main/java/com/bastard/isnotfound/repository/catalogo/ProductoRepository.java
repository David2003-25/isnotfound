package com.bastard.isnotfound.repository.catalogo;

import com.bastard.isnotfound.model.catalogo.Producto;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductoRepository extends JpaRepository<Producto, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Producto p WHERE p.id = :id")
    Optional<Producto> findByIdForUpdate(@Param("id") UUID id);

    @Override
    @EntityGraph(attributePaths = {"categoria", "unidadMedida"})
    List<Producto> findAll();

    @EntityGraph(attributePaths = {"categoria", "unidadMedida"})
    Optional<Producto> findByCodigoProducto(String codigoProducto);

    boolean existsByCodigoProducto(String codigoProducto);

    boolean existsByCodigoProductoAndIdNot(String codigoProducto, UUID id);

    @EntityGraph(attributePaths = {"categoria", "unidadMedida"})
    List<Producto> findByCategoriaId(Integer categoriaId);

    @EntityGraph(attributePaths = {"categoria", "unidadMedida"})
    List<Producto> findByEstado(Boolean estado);


    @Query("""
            SELECT CASE WHEN (
                EXISTS (SELECT 1 FROM ProductoPresentacion pp WHERE pp.producto.id = :productoId)
                OR EXISTS (SELECT 1 FROM MovimientoInventario m WHERE m.productoAlmacen.producto.id = :productoId)
                OR EXISTS (SELECT 1 FROM DetallePedido dp WHERE dp.productoProveedor.producto.id = :productoId)
                OR EXISTS (SELECT 1 FROM DetalleCompra dc WHERE dc.productoProveedor.producto.id = :productoId)
                OR EXISTS (SELECT 1 FROM DetalleProforma dpf WHERE dpf.producto.id = :productoId)
                OR EXISTS (SELECT 1 FROM DetalleVenta dv WHERE dv.producto.id = :productoId)
                OR EXISTS (SELECT 1 FROM DetalleTraslado dt WHERE dt.producto.id = :productoId)
            ) THEN true ELSE false END
            """)
    boolean tieneHistoriaOperativa(@Param("productoId") UUID productoId);
}
