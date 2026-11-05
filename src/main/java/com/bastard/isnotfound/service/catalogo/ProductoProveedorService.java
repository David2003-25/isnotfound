package com.bastard.isnotfound.service.catalogo;

import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.catalogo.ProductoProveedor;
import com.bastard.isnotfound.model.compras.Proveedor;
import com.bastard.isnotfound.repository.catalogo.ProductoProveedorRepository;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.compras.ProveedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductoProveedorService {

    private final ProductoProveedorRepository productoProveedorRepository;
    private final ProductoRepository productoRepository;
    private final ProveedorRepository proveedorRepository;

    public ProductoProveedor asociarProductoProveedor(
        UUID productoId,
        UUID proveedorId,
        String codigoProveedor,
        BigDecimal precioReferencial,
        String moneda
    ) {
        if (productoProveedorRepository.existsByProductoIdAndProveedorId(productoId, proveedorId)) {
            throw new IllegalArgumentException("El producto ya se encuentra asociado a este proveedor.");
        }

        Producto producto = productoRepository.findById(productoId)
            .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con ID: " + productoId));

        Proveedor proveedor = proveedorRepository.findById(proveedorId)
            .orElseThrow(() -> new IllegalArgumentException("Proveedor no encontrado con ID: " + proveedorId));

        ProductoProveedor asociacion = new ProductoProveedor();
        asociacion.setProducto(producto);
        asociacion.setProveedor(proveedor);
        asociacion.setCodigoProveedor(codigoProveedor);
        asociacion.setPrecioReferencial(precioReferencial);
        asociacion.setMoneda(moneda != null ? moneda.toUpperCase().trim() : "PEN");

        return productoProveedorRepository.save(asociacion);
    }

    public ProductoProveedor actualizarCondiciones(
        UUID id,
        String codigoProveedor,
        BigDecimal precioReferencial,
        String moneda
    ) {
        ProductoProveedor asociacion = productoProveedorRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Asociación no encontrada con ID: " + id));

        if (codigoProveedor != null) asociacion.setCodigoProveedor(codigoProveedor);
        if (precioReferencial != null) asociacion.setPrecioReferencial(precioReferencial);
        if (moneda != null) asociacion.setMoneda(moneda.toUpperCase().trim());

        return productoProveedorRepository.save(asociacion);
    }

    public void eliminarAsociacion(UUID id) {
        productoProveedorRepository.deleteById(id);
    }

    public List<ProductoProveedor> listarPorProducto(UUID productoId) {
        return productoProveedorRepository.findByProductoId(productoId);
    }

    public List<ProductoProveedor> listarPorProveedor(UUID proveedorId) {
        return productoProveedorRepository.findByProveedorId(proveedorId);
    }
}

