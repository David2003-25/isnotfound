package com.bastard.isnotfound.service.compras;

import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.catalogo.ProductoPresentacion;
import com.bastard.isnotfound.model.catalogo.ProductoProveedor;
import com.bastard.isnotfound.model.compras.Compra;
import com.bastard.isnotfound.model.compras.DetalleCompra;
import com.bastard.isnotfound.model.compras.Pedido;
import com.bastard.isnotfound.model.compras.Proveedor;
import com.bastard.isnotfound.model.inventario.MovimientoInventario;
import com.bastard.isnotfound.model.inventario.ProductoAlmacen;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.catalogo.ProductoPresentacionRepository;
import com.bastard.isnotfound.repository.catalogo.ProductoProveedorRepository;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.compras.CompraRepository;
import com.bastard.isnotfound.repository.compras.DetalleCompraRepository;
import com.bastard.isnotfound.repository.compras.PedidoRepository;
import com.bastard.isnotfound.repository.compras.ProveedorRepository;
import com.bastard.isnotfound.repository.inventario.MovimientoInventarioRepository;
import com.bastard.isnotfound.repository.inventario.ProductoAlmacenRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.inventario.InventarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CompraService {

    private final CompraRepository compraRepository;
    private final DetalleCompraRepository detalleCompraRepository;
    private final PedidoRepository pedidoRepository;
    private final ProveedorRepository proveedorRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoProveedorRepository productoProveedorRepository;
    private final ProductoPresentacionRepository productoPresentacionRepository;
    private final ProductoRepository productoRepository;
    private final ProductoAlmacenRepository productoAlmacenRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;
    private final InventarioService inventarioService;

    public static class DistribucionAlmacenInput {
        public UUID almacenId;
        public BigDecimal cantidad;

        public DistribucionAlmacenInput(UUID almacenId, BigDecimal cantidad) {
            this.almacenId = almacenId;
            this.cantidad = cantidad;
        }
    }

    public static class ItemCompraInput {
        public UUID productoProveedorId;
        public UUID productoPresentacionId;
        public BigDecimal cantidad;
        public BigDecimal precioUnitario;
        public BigDecimal descuento;
        public List<DistribucionAlmacenInput> distribuciones;

        public ItemCompraInput(
            UUID productoProveedorId,
            UUID productoPresentacionId,
            BigDecimal cantidad,
            BigDecimal precioUnitario,
            BigDecimal descuento,
            List<DistribucionAlmacenInput> distribuciones
        ) {
            this.productoProveedorId = productoProveedorId;
            this.productoPresentacionId = productoPresentacionId;
            this.cantidad = cantidad;
            this.precioUnitario = precioUnitario;
            this.descuento = descuento != null ? descuento : BigDecimal.ZERO;
            this.distribuciones = distribuciones;
        }
    }

    // Único método de esta clase con @Transactional por modificar múltiples tablas atómicamente
    @Transactional
    public Compra registrarCompra(
        UUID usuarioId,
        UUID pedidoId,
        UUID proveedorId,
        String moneda,
        List<ItemCompraInput> items
    ) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("La compra debe incluir al menos un producto.");
        }

        // RN028: Validar que un pedido no tenga más de una compra registrada
        if (pedidoId != null && compraRepository.existsByPedidoId(pedidoId)) {
            throw new IllegalStateException("El pedido con ID " + pedidoId + " ya tiene una compra registrada.");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con ID: " + usuarioId));

        Proveedor proveedor = proveedorRepository.findById(proveedorId)
            .orElseThrow(() -> new IllegalArgumentException("Proveedor no encontrado con ID: " + proveedorId));

        Pedido pedido = null;
        if (pedidoId != null) {
            pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new IllegalArgumentException("Pedido no encontrado con ID: " + pedidoId));
            pedido.setEstado("ATENDIDO");
            pedidoRepository.save(pedido);
        }

        // RN029: Las compras no tienen borrador; se confirman directamente
        Compra compra = new Compra();
        compra.setUsuario(usuario);
        compra.setPedido(pedido);
        compra.setProveedor(proveedor);
        compra.setFechaRegistro(LocalDateTime.now());
        compra.setMoneda(moneda != null ? moneda.toUpperCase().trim() : "PEN");

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuentos = BigDecimal.ZERO;

        Compra compraGuardada = compraRepository.save(compra);

        for (ItemCompraInput item : items) {
            ProductoProveedor pp = productoProveedorRepository.findById(item.productoProveedorId)
                .orElseThrow(() -> new IllegalArgumentException("Asociación Producto-Proveedor no encontrada con ID: " + item.productoProveedorId));

            Producto producto = pp.getProducto();
            ProductoPresentacion pres = null;
            BigDecimal factorConversion = BigDecimal.ONE;

            if (item.productoPresentacionId != null) {
                pres = productoPresentacionRepository.findById(item.productoPresentacionId).orElse(null);
                if (pres != null) {
                    factorConversion = pres.getCantidadPresentacion();
                }
            }

            // RN032: La suma de las cantidades asignadas a los almacenes debe coincidir con la cantidad comprada
            BigDecimal sumaDistribuida = BigDecimal.ZERO;
            if (item.distribuciones == null || item.distribuciones.isEmpty()) {
                throw new IllegalArgumentException("Debe especificar la distribución en almacenes para el producto: " + producto.getNombre());
            }

            for (DistribucionAlmacenInput dist : item.distribuciones) {
                sumaDistribuida = sumaDistribuida.add(dist.cantidad);
            }

            if (sumaDistribuida.compareTo(item.cantidad) != 0) {
                throw new IllegalStateException("La distribución entre almacenes (" + sumaDistribuida + ") no coincide con la cantidad comprada (" + item.cantidad + ") para: " + producto.getNombre());
            }

            // Guardar detalle compra (RN035: precio real de compra se conserva)
            BigDecimal totalLinea = item.cantidad.multiply(item.precioUnitario).subtract(item.descuento);
            DetalleCompra detalle = new DetalleCompra();
            detalle.setCompra(compraGuardada);
            detalle.setProductoProveedor(pp);
            detalle.setProductoPresentacion(pres);
            detalle.setCantidad(item.cantidad);
            detalle.setPrecioUnitario(item.precioUnitario);
            detalle.setDescuento(item.descuento);
            detalle.setTotal(totalLinea);
            detalleCompraRepository.save(detalle);

            subtotal = subtotal.add(item.cantidad.multiply(item.precioUnitario));
            descuentos = descuentos.add(item.descuento);

            // RN022, RN033, RN034: Impacto en inventario expresado en unidad base del producto
            BigDecimal cantidadEnUnidadBaseTotal = item.cantidad.multiply(factorConversion);

            // Incrementar stock físico global del producto (RN044)
            producto.setStockFisico(producto.getStockFisico().add(cantidadEnUnidadBaseTotal));
            productoRepository.save(producto);

            // Distribuir e ingresar en cada almacén
            for (DistribucionAlmacenInput dist : item.distribuciones) {
                BigDecimal cantidadEnUnidadBase = dist.cantidad.multiply(factorConversion);

                ProductoAlmacen pa = inventarioService.obtenerOCrearProductoAlmacen(dist.almacenId, producto.getId());
                BigDecimal stockInicial = pa.getStockFisico();
                BigDecimal stockResultante = stockInicial.add(cantidadEnUnidadBase);

                pa.setStockFisico(stockResultante);
                productoAlmacenRepository.save(pa);

                // RN034, RN047, RN048: Kardex
                MovimientoInventario movimiento = new MovimientoInventario();
                movimiento.setProductoAlmacen(pa);
                movimiento.setUsuario(usuario);
                movimiento.setFechaMovimiento(LocalDateTime.now());
                movimiento.setTipo("EN");
                movimiento.setOrigenTipo("COMPRA");
                movimiento.setDocumentoOrigenId(compraGuardada.getId());
                movimiento.setStockInicial(stockInicial);
                movimiento.setCantidad(cantidadEnUnidadBase);
                movimiento.setStockResultante(stockResultante);
                movimiento.setDescripcion("Ingreso por Compra ID: " + compraGuardada.getId());
                movimientoInventarioRepository.save(movimiento);
            }
        }

        BigDecimal base = subtotal.subtract(descuentos);
        BigDecimal igv = base.multiply(new BigDecimal("0.18"));
        BigDecimal importeTotal = base.add(igv);

        compraGuardada.setSubtotal(subtotal);
        compraGuardada.setDescuentos(descuentos);
        compraGuardada.setIgv(igv);
        compraGuardada.setImporteTotal(importeTotal);

        return compraRepository.save(compraGuardada);
    }

    public Compra obtenerPorId(UUID id) {
        return compraRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Compra no encontrada con ID: " + id));
    }

    public List<Compra> listarTodas() {
        return compraRepository.findAll();
    }

    public List<Compra> listarPorProveedor(UUID proveedorId) {
        return compraRepository.findByProveedorId(proveedorId);
    }

    public List<DetalleCompra> listarDetalles(UUID compraId) {
        return detalleCompraRepository.findByCompraId(compraId);
    }
}

