package com.bastard.isnotfound.repository.inventario;

import com.bastard.isnotfound.model.inventario.MovimientoInventario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Objects;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface MovimientoInventarioRepository
        extends JpaRepository<MovimientoInventario, UUID>, JpaSpecificationExecutor<MovimientoInventario> {

    List<MovimientoInventario> findByProductoAlmacenIdOrderByFechaMovimientoDesc(UUID productoAlmacenId);

    default List<MovimientoInventario> findKardexLocal(UUID sucursalId, UUID productoId,
            UUID almacenId, UUID documentoId, String tipo, LocalDateTime desde, LocalDateTime hasta) {
        Objects.requireNonNull(sucursalId, "La sucursal es obligatoria");
        Specification<MovimientoInventario> filtros = (root, query, cb) -> {
            var pa = root.join("productoAlmacen");
            var almacen = pa.join("almacen");
            List<Predicate> condiciones = new ArrayList<>();
            condiciones.add(cb.equal(almacen.get("sucursal").get("id"), sucursalId));
            if (productoId != null) condiciones.add(cb.equal(pa.get("producto").get("id"), productoId));
            if (almacenId != null) condiciones.add(cb.equal(almacen.get("id"), almacenId));
            if (documentoId != null) condiciones.add(cb.equal(root.get("documentoOrigenId"), documentoId));
            if (tipo != null) condiciones.add(cb.equal(root.get("tipo"), tipo));
            if (desde != null) condiciones.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("fechaMovimiento"), desde));
            if (hasta != null) condiciones.add(cb.lessThanOrEqualTo(root.<LocalDateTime>get("fechaMovimiento"), hasta));
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
        return findAll(filtros, Sort.by(Sort.Direction.DESC, "fechaMovimiento", "id"));
    }

    List<MovimientoInventario> findByDocumentoOrigenId(UUID documentoOrigenId);

    List<MovimientoInventario> findByFechaMovimientoBetweenOrderByFechaMovimientoDesc(LocalDateTime inicio, LocalDateTime fin);
}
