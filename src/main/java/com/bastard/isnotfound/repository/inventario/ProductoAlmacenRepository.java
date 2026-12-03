package com.bastard.isnotfound.repository.inventario;

import com.bastard.isnotfound.model.inventario.ProductoAlmacen;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductoAlmacenRepository extends JpaRepository<ProductoAlmacen, UUID> {

    List<ProductoAlmacen> findByProductoIdAndAlmacenSucursalId(UUID productoId, UUID sucursalId);
    @Query("SELECT COALESCE(SUM(pa.stockFisico),0) FROM ProductoAlmacen pa WHERE pa.producto.id=:productoId AND pa.almacen.sucursal.id=:sucursalId AND pa.almacen.estado=true")
    BigDecimal fisicoLocal(@Param("productoId") UUID productoId, @Param("sucursalId") UUID sucursalId);
    @Query("SELECT COALESCE(SUM(pa.stockRevision),0) FROM ProductoAlmacen pa WHERE pa.producto.id=:productoId AND pa.almacen.sucursal.id=:sucursalId AND pa.almacen.estado=true")
    BigDecimal revisionLocal(@Param("productoId") UUID productoId, @Param("sucursalId") UUID sucursalId);
    @Query("SELECT pa.producto.id AS productoId, SUM(pa.stockFisico) AS stockFisico, SUM(pa.stockRevision) AS stockRevision FROM ProductoAlmacen pa WHERE pa.producto.id IN :ids AND pa.almacen.sucursal.id=:sucursalId AND pa.almacen.estado=true GROUP BY pa.producto.id")
    List<StockGlobalProjection> stocksLocales(@Param("ids") Collection<UUID> ids, @Param("sucursalId") UUID sucursalId);
    interface StockGlobalProjection {
        UUID getProductoId();
        BigDecimal getStockFisico();
        BigDecimal getStockRevision();
    }

    Optional<ProductoAlmacen> findByAlmacenIdAndProductoId(UUID almacenId, UUID productoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pa FROM ProductoAlmacen pa WHERE pa.almacen.id = :almacenId AND pa.producto.id = :productoId")
    Optional<ProductoAlmacen> findByAlmacenIdAndProductoIdForUpdate(
            @Param("almacenId") UUID almacenId,
            @Param("productoId") UUID productoId);

    List<ProductoAlmacen> findByAlmacenId(UUID almacenId);

    List<ProductoAlmacen> findByProductoId(UUID productoId);

    boolean existsByAlmacenIdAndProductoId(UUID almacenId, UUID productoId);

    @Query("SELECT CASE WHEN COUNT(pa) > 0 THEN true ELSE false END FROM ProductoAlmacen pa WHERE pa.almacen.id = :almacenId AND (pa.stockFisico > 0 OR pa.stockRevision > 0)")
    boolean existsStockPositivoByAlmacenId(@Param("almacenId") UUID almacenId);

    @Query("SELECT pa.producto.id AS productoId, COALESCE(SUM(pa.stockFisico), 0) AS stockFisico, COALESCE(SUM(pa.stockRevision), 0) AS stockRevision FROM ProductoAlmacen pa WHERE pa.producto.id IN :ids AND pa.almacen.estado = true GROUP BY pa.producto.id")
    List<StockGlobalProjection> consultarStocksPorProductos(@Param("ids") Collection<UUID> ids);

    @Query("SELECT COALESCE(SUM(pa.stockFisico), 0) FROM ProductoAlmacen pa WHERE pa.producto.id = :productoId AND pa.almacen.estado = true")
    BigDecimal sumStockFisicoActivoByProductoId(@Param("productoId") UUID productoId);

    @Query("SELECT COALESCE(SUM(pa.stockRevision), 0) FROM ProductoAlmacen pa WHERE pa.producto.id = :productoId AND pa.almacen.estado = true")
    BigDecimal sumStockRevisionActivoByProductoId(@Param("productoId") UUID productoId);
}
