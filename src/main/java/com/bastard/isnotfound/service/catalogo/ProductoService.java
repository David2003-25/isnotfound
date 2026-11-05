package com.bastard.isnotfound.service.catalogo;

import com.bastard.isnotfound.model.catalogo.Categoria;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.catalogo.ProductoPresentacion;
import com.bastard.isnotfound.model.catalogo.UnidadMedida;
import com.bastard.isnotfound.repository.catalogo.CategoriaRepository;
import com.bastard.isnotfound.repository.catalogo.ProductoPresentacionRepository;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.catalogo.UnidadMedidaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final UnidadMedidaRepository unidadMedidaRepository;
    private final ProductoPresentacionRepository productoPresentacionRepository;

    public Producto crearProducto(
        Integer categoriaId,
        Integer unidadMedidaId,
        String nombre,
        String codigoProducto,
        BigDecimal pesoUnitario,
        BigDecimal precioUnitarioVenta,
        BigDecimal stockMinimo
    ) {
        // RN016: Cada producto tendrá un código único
        if (productoRepository.existsByCodigoProducto(codigoProducto)) {
            throw new IllegalArgumentException("Ya existe un producto con el código: " + codigoProducto);
        }

        // RN017: Categoría
        Categoria categoria = categoriaRepository.findById(categoriaId)
            .orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada con ID: " + categoriaId));

        // RN018: Unidad de medida base
        UnidadMedida unidadMedida = unidadMedidaRepository.findById(unidadMedidaId)
            .orElseThrow(() -> new IllegalArgumentException("Unidad de medida no encontrada con ID: " + unidadMedidaId));

        Producto producto = new Producto();
        producto.setCategoria(categoria);
        producto.setUnidadMedida(unidadMedida);
        producto.setNombre(nombre.trim());
        producto.setCodigoProducto(codigoProducto.trim().toUpperCase());
        producto.setPesoUnitario(pesoUnitario);
        producto.setPrecioUnitarioVenta(precioUnitarioVenta);
        producto.setStockMinimo(stockMinimo != null ? stockMinimo : BigDecimal.ZERO);
        producto.setStockFisico(BigDecimal.ZERO);
        producto.setStockReservado(BigDecimal.ZERO);
        producto.setStockRevision(BigDecimal.ZERO);
        producto.setEstado(true);

        return productoRepository.save(producto);
    }

    public Producto actualizarProducto(
        UUID id,
        Integer categoriaId,
        Integer unidadMedidaId,
        String nombre,
        BigDecimal pesoUnitario,
        BigDecimal precioUnitarioVenta,
        BigDecimal stockMinimo
    ) {
        Producto producto = productoRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con ID: " + id));

        if (categoriaId != null) {
            Categoria categoria = categoriaRepository.findById(categoriaId)
                .orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada con ID: " + categoriaId));
            producto.setCategoria(categoria);
        }
        if (unidadMedidaId != null) {
            UnidadMedida unidadMedida = unidadMedidaRepository.findById(unidadMedidaId)
                .orElseThrow(() -> new IllegalArgumentException("Unidad de medida no encontrada con ID: " + unidadMedidaId));
            producto.setUnidadMedida(unidadMedida);
        }
        if (nombre != null) producto.setNombre(nombre.trim());
        if (pesoUnitario != null) producto.setPesoUnitario(pesoUnitario);
        if (precioUnitarioVenta != null) producto.setPrecioUnitarioVenta(precioUnitarioVenta);
        if (stockMinimo != null) producto.setStockMinimo(stockMinimo);

        return productoRepository.save(producto);
    }

    public void desactivarProducto(UUID id) {
        Producto producto = productoRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con ID: " + id));
        producto.setEstado(false);
        productoRepository.save(producto);
    }

    public void reactivarProducto(UUID id) {
        Producto producto = productoRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con ID: " + id));
        producto.setEstado(true);
        productoRepository.save(producto);
    }

    // RN019 y RN020: Presentaciones comerciales con factor de conversión
    public ProductoPresentacion agregarPresentacion(UUID productoId, String nombre, BigDecimal cantidadPresentacion) {
        Producto producto = productoRepository.findById(productoId)
            .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con ID: " + productoId));

        if (productoPresentacionRepository.existsByProductoIdAndNombre(productoId, nombre)) {
            throw new IllegalArgumentException("Ya existe una presentación con el nombre: " + nombre + " para este producto.");
        }

        ProductoPresentacion presentacion = new ProductoPresentacion();
        presentacion.setProducto(producto);
        presentacion.setNombre(nombre.trim());
        presentacion.setCantidadPresentacion(cantidadPresentacion);
        presentacion.setEstado(true);

        return productoPresentacionRepository.save(presentacion);
    }

    // RN024: Desactivar presentación
    public void desactivarPresentacion(UUID presentacionId) {
        ProductoPresentacion presentacion = productoPresentacionRepository.findById(presentacionId)
            .orElseThrow(() -> new IllegalArgumentException("Presentación no encontrada con ID: " + presentacionId));
        presentacion.setEstado(false);
        productoPresentacionRepository.save(presentacion);
    }

    public List<ProductoPresentacion> listarPresentaciones(UUID productoId, boolean soloActivas) {
        return soloActivas
            ? productoPresentacionRepository.findByProductoIdAndEstadoTrue(productoId)
            : productoPresentacionRepository.findByProductoId(productoId);
    }

    public Producto obtenerPorId(UUID id) {
        return productoRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con ID: " + id));
    }

    public Producto obtenerPorCodigo(String codigo) {
        return productoRepository.findByCodigoProducto(codigo.trim().toUpperCase())
            .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con código: " + codigo));
    }

    public List<Producto> listarTodos() {
        return productoRepository.findAll();
    }

    public List<Producto> listarPorCategoria(Integer categoriaId) {
        return productoRepository.findByCategoriaId(categoriaId);
    }

    public List<Producto> listarPorEstado(Boolean estado) {
        return productoRepository.findByEstado(estado);
    }

    // RN085: Alertas de bajo stock
    public List<Producto> listarProductosConBajoStock() {
        return productoRepository.findProductosConBajoStock();
    }
}

