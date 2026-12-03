package com.bastard.isnotfound.repository.logistica;

import com.bastard.isnotfound.model.logistica.DetalleGuiaRemision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DetalleGuiaRemisionRepository extends JpaRepository<DetalleGuiaRemision, UUID> {
    interface SumaDetalleProjection {
        UUID getDetalleVentaId();
        BigDecimal getTotal();
    }

    List<DetalleGuiaRemision> findByGuiaRemisionId(UUID guiaRemisionId);

    @Query("SELECT COALESCE(SUM(d.cantidad), 0) FROM DetalleGuiaRemision d WHERE d.detalleVenta.id = :detalleVentaId AND d.guiaRemision.venta IS NOT NULL")
    BigDecimal sumDespachadoByDetalleVentaId(@Param("detalleVentaId") UUID detalleVentaId);

    @Query("SELECT d.detalleVenta.id AS detalleVentaId, COALESCE(SUM(d.cantidad), 0) AS total FROM DetalleGuiaRemision d WHERE d.detalleVenta.venta.id IN :ventaIds AND d.guiaRemision.venta IS NOT NULL GROUP BY d.detalleVenta.id")
    List<SumaDetalleProjection> sumDespachadoAgrupadoByVentaIds(@Param("ventaIds") Collection<UUID> ventaIds);
}
