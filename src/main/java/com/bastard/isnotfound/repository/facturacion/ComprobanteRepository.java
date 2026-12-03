package com.bastard.isnotfound.repository.facturacion;

import com.bastard.isnotfound.model.facturacion.Comprobante;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ComprobanteRepository extends JpaRepository<Comprobante, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Comprobante c WHERE c.id = :id")
    Optional<Comprobante> findByIdForUpdate(@Param("id") UUID id);

    Optional<Comprobante> findByVentaId(UUID ventaId);

    List<Comprobante> findByComprobanteReferenciaIdOrderByFechaEmisionAsc(UUID comprobanteReferenciaId);

    @Query("SELECT c FROM Comprobante c LEFT JOIN c.venta v LEFT JOIN c.comprobanteReferencia cr WHERE v.id = :ventaId OR cr.venta.id = :ventaId ORDER BY c.fechaEmision ASC, c.id ASC")
    List<Comprobante> findAllRelacionadosAVenta(@Param("ventaId") UUID ventaId);

    @Query("SELECT COALESCE(SUM(c.importeTotal), 0) FROM Comprobante c WHERE c.comprobanteReferencia.id = :facturaId AND c.serie.tipoDocumento = :tipoDocumento")
    BigDecimal sumTotalNotasByFacturaAndTipo(@Param("facturaId") UUID facturaId, @Param("tipoDocumento") String tipoDocumento);

    @Query("SELECT COALESCE(SUM(c.otrosCargos), 0) FROM Comprobante c WHERE c.comprobanteReferencia.id = :facturaId AND c.serie.tipoDocumento = :tipoDocumento")
    BigDecimal sumOtrosCargosByFacturaAndTipo(@Param("facturaId") UUID facturaId, @Param("tipoDocumento") String tipoDocumento);

    java.util.List<Comprobante> findBySerieSucursalId(java.util.UUID sucursalId);
    java.util.Optional<Comprobante> findByIdAndSerieSucursalId(java.util.UUID id, java.util.UUID sucursalId);
}
