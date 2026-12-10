package com.bastard.isnotfound.repository.ventas;

import com.bastard.isnotfound.model.ventas.DetalleProforma;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface DetalleProformaRepository extends JpaRepository<DetalleProforma, UUID> {

    List<DetalleProforma> findByProformaId(UUID proformaId);

    @Modifying
    @Query("""
            UPDATE DetalleProforma d SET d.codigoProducto = :codigo
            WHERE d.producto.id = :productoId AND d.codigoProducto IS NULL
            """)
    void fijarCodigoHistoricoPendiente(@Param("productoId") UUID productoId, @Param("codigo") String codigo);
}

