package com.bastard.isnotfound.repository.catalogo;

import com.bastard.isnotfound.model.catalogo.Producto;
import jakarta.persistence.LockModeType;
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

    Optional<Producto> findByCodigoProducto(String codigoProducto);

    boolean existsByCodigoProducto(String codigoProducto);

    List<Producto> findByCategoriaId(Integer categoriaId);

    List<Producto> findByEstado(Boolean estado);

    @Query("SELECT p FROM Producto p WHERE p.estado = true AND (p.stockFisico - p.stockReservado - p.stockRevision) <= p.stockMinimo")
    List<Producto> findProductosConBajoStock();
}

