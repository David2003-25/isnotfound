package com.bastard.isnotfound.service.inventario;

import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.inventario.Almacen;
import com.bastard.isnotfound.model.inventario.MovimientoInventario;
import com.bastard.isnotfound.model.inventario.ProductoAlmacen;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.inventario.MovimientoInventarioRepository;
import com.bastard.isnotfound.repository.inventario.ProductoAlmacenRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InventarioService {

    private final ProductoAlmacenRepository productoAlmacenRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;
    private final ProductoRepository productoRepository;
    private final AlmacenRepository almacenRepository;
    private final UsuarioRepository usuarioRepository;

    public ProductoAlmacen obtenerOCrearProductoAlmacen(UUID almacenId, UUID productoId) {
        return productoAlmacenRepository.findByAlmacenIdAndProductoId(almacenId, productoId)
            .orElseGet(() -> {
                Almacen almacen = almacenRepository.findById(almacenId)
                    .orElseThrow(() -> new IllegalArgumentException("Almacén no encontrado con ID: " + almacenId));
                Producto producto = productoRepository.findById(productoId)
                    .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con ID: " + productoId));

                ProductoAlmacen nuevo = new ProductoAlmacen();
                nuevo.setAlmacen(almacen);
                nuevo.setProducto(producto);
                nuevo.setStockFisico(BigDecimal.ZERO);
                nuevo.setStockRevision(BigDecimal.ZERO);
                return productoAlmacenRepository.save(nuevo);
            });
    }

    @Transactional
    public MovimientoInventario registrarAjuste(
        UUID almacenId,
        UUID productoId,
        UUID usuarioId,
        String tipo, // "EN" o "SA"
        BigDecimal cantidad,
        String motivo,
        String descripcion
    ) {
        if (!"EN".equalsIgnoreCase(tipo) && !"SA".equalsIgnoreCase(tipo)) {
            throw new IllegalArgumentException("El tipo de ajuste debe ser 'EN' (Entrada) o 'SA' (Salida).");
        }
        if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor a cero.");
        }

        ProductoAlmacen pa = obtenerOCrearProductoAlmacen(almacenId, productoId);
        Producto producto = pa.getProducto();
        Usuario usuario = usuarioId != null ? usuarioRepository.findById(usuarioId).orElse(null) : null;

        BigDecimal stockInicial = pa.getStockFisico();
        BigDecimal stockResultante;

        if ("EN".equalsIgnoreCase(tipo)) {
            stockResultante = stockInicial.add(cantidad);
            pa.setStockFisico(stockResultante);
            producto.setStockFisico(producto.getStockFisico().add(cantidad));
        } else {
            if (stockInicial.compareTo(cantidad) < 0) {
                throw new IllegalStateException("Stock físico insuficiente en el almacén para realizar el ajuste de salida.");
            }
            stockResultante = stockInicial.subtract(cantidad);
            pa.setStockFisico(stockResultante);
            producto.setStockFisico(producto.getStockFisico().subtract(cantidad));
        }

        productoAlmacenRepository.save(pa);
        productoRepository.save(producto);

        MovimientoInventario movimiento = new MovimientoInventario();
        movimiento.setProductoAlmacen(pa);
        movimiento.setUsuario(usuario);
        movimiento.setFechaMovimiento(LocalDateTime.now());
        movimiento.setTipo(tipo.toUpperCase());
        movimiento.setOrigenTipo(motivo != null ? motivo.toUpperCase() : "AJUSTE");
        movimiento.setStockInicial(stockInicial);
        movimiento.setCantidad(cantidad);
        movimiento.setStockResultante(stockResultante);
        movimiento.setDescripcion(descripcion);

        return movimientoInventarioRepository.save(movimiento);
    }

    // RN048: Consulta de Kardex
    public List<MovimientoInventario> listarKardex(UUID productoId, UUID almacenId) {
        return movimientoInventarioRepository.findKardex(productoId, almacenId);
    }

    public List<ProductoAlmacen> obtenerStockPorAlmacen(UUID almacenId) {
        return productoAlmacenRepository.findByAlmacenId(almacenId);
    }

    public List<ProductoAlmacen> obtenerStockPorProducto(UUID productoId) {
        return productoAlmacenRepository.findByProductoId(productoId);
    }
}

