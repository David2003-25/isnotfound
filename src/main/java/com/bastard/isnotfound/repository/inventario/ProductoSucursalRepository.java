package com.bastard.isnotfound.repository.inventario;
import com.bastard.isnotfound.model.inventario.ProductoSucursal;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ProductoSucursalRepository extends JpaRepository<ProductoSucursal, UUID> {
 Optional<ProductoSucursal> findByProductoIdAndSucursalId(UUID productoId, UUID sucursalId);
 List<ProductoSucursal> findBySucursalIdAndProductoIdIn(UUID sucursalId, Collection<UUID> productoIds);
 boolean existsByProductoIdAndStockReservadoGreaterThan(UUID productoId, java.math.BigDecimal cantidad);
}
