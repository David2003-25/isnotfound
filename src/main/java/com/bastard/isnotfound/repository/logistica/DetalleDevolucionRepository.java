package com.bastard.isnotfound.repository.logistica;

import com.bastard.isnotfound.model.logistica.DetalleDevolucion;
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

public interface DetalleDevolucionRepository extends JpaRepository<DetalleDevolucion, UUID> {
    interface SumaDetalleProjection {
        UUID getDetalleVentaId();
        BigDecimal getTotal();
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DetalleDevolucion d WHERE d.id = :id")
    Optional<DetalleDevolucion> findByIdForUpdate(@Param("id") UUID id);

    List<DetalleDevolucion> findByDevolucionId(UUID devolucionId);

    @Query("SELECT COALESCE(SUM(d.cantidadRecibida), 0) FROM DetalleDevolucion d WHERE d.detalleVenta.id = :detalleVentaId")
    BigDecimal sumDevueltoByDetalleVentaId(@Param("detalleVentaId") UUID detalleVentaId);

    @Query("SELECT d.detalleVenta.id AS detalleVentaId, COALESCE(SUM(d.cantidadRecibida), 0) AS total FROM DetalleDevolucion d WHERE d.detalleVenta.venta.id IN :ventaIds GROUP BY d.detalleVenta.id")
    List<SumaDetalleProjection> sumDevueltoAgrupadoByVentaIds(@Param("ventaIds") Collection<UUID> ventaIds);
}
