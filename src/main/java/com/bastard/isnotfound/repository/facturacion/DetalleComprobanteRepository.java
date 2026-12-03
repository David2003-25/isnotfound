package com.bastard.isnotfound.repository.facturacion;

import com.bastard.isnotfound.model.facturacion.DetalleComprobante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DetalleComprobanteRepository extends JpaRepository<DetalleComprobante, UUID> {
    interface SumaDetalleProjection {
        UUID getDetalleVentaId();
        BigDecimal getTotal();
    }

    interface SumaComponentesProjection {
        BigDecimal getCantidad();
        BigDecimal getDescuento();
        BigDecimal getIgv();
        BigDecimal getTotal();
    }

    List<DetalleComprobante> findByComprobanteId(UUID comprobanteId);

    @Query("""
            SELECT COALESCE(SUM(d.cantidad), 0)
            FROM DetalleComprobante d
            WHERE d.detalleReferencia.detalleVenta.id = :detalleVentaId
              AND d.comprobante.serie.tipoDocumento = 'NOTA_CREDITO'
              AND d.comprobante.motivo IN ('ANULACION_OPERACION', 'CANCELACION_PARCIAL')
            """)
    BigDecimal sumCanceladoByDetalleVentaId(@Param("detalleVentaId") UUID detalleVentaId);

    @Query("""
            SELECT d.detalleReferencia.detalleVenta.id AS detalleVentaId, COALESCE(SUM(d.cantidad), 0) AS total
            FROM DetalleComprobante d
            WHERE d.detalleReferencia.detalleVenta.venta.id IN :ventaIds
              AND d.comprobante.serie.tipoDocumento = 'NOTA_CREDITO'
              AND d.comprobante.motivo IN ('ANULACION_OPERACION', 'CANCELACION_PARCIAL')
            GROUP BY d.detalleReferencia.detalleVenta.id
            """)
    List<SumaDetalleProjection> sumCanceladoAgrupadoByVentaIds(@Param("ventaIds") Collection<UUID> ventaIds);

    @Query("""
            SELECT COALESCE(SUM(d.cantidad), 0)
            FROM DetalleComprobante d
            WHERE d.comprobante.devolucion.id = :devolucionId
              AND d.detalleReferencia.detalleVenta.id = :detalleVentaId
              AND d.comprobante.serie.tipoDocumento = 'NOTA_CREDITO'
              AND d.comprobante.motivo = 'DEVOLUCION'
            """)
    BigDecimal sumDevueltoAcreditadoByDevolucionAndDetalleVenta(
            @Param("devolucionId") UUID devolucionId,
            @Param("detalleVentaId") UUID detalleVentaId);

    @Query("""
            SELECT COALESCE(SUM(d.total), 0)
            FROM DetalleComprobante d
            WHERE d.detalleReferencia.id = :detalleFacturaId
              AND d.comprobante.serie.tipoDocumento = :tipoDocumento
            """)
    BigDecimal sumTotalPorDetalleFacturaYTipo(
            @Param("detalleFacturaId") UUID detalleFacturaId,
            @Param("tipoDocumento") String tipoDocumento);

    @Query("""
            SELECT COALESCE(SUM(d.cantidad), 0) AS cantidad,
                   COALESCE(SUM(d.descuento), 0) AS descuento,
                   COALESCE(SUM(d.igv), 0) AS igv,
                   COALESCE(SUM(d.total), 0) AS total
            FROM DetalleComprobante d
            WHERE d.detalleReferencia.id = :detalleFacturaId
              AND d.comprobante.serie.tipoDocumento = :tipoDocumento
            """)
    SumaComponentesProjection sumComponentesPorDetalleFacturaYTipo(
            @Param("detalleFacturaId") UUID detalleFacturaId,
            @Param("tipoDocumento") String tipoDocumento);
}
