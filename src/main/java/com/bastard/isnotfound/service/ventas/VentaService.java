package com.bastard.isnotfound.service.ventas;

import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.model.ventas.Cliente;
import com.bastard.isnotfound.model.ventas.DetalleVenta;
import com.bastard.isnotfound.model.ventas.Proforma;
import com.bastard.isnotfound.model.ventas.Venta;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.repository.ventas.ClienteRepository;
import com.bastard.isnotfound.repository.ventas.DetalleVentaRepository;
import com.bastard.isnotfound.repository.ventas.ProformaRepository;
import com.bastard.isnotfound.repository.ventas.VentaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VentaService {

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final ProformaRepository proformaRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoRepository productoRepository;

    public static class ItemVentaInput {
        public UUID productoId;
        public BigDecimal cantidad;
        public BigDecimal precioUnitario;
        public BigDecimal descuento;
        public String tipoAfeccion;

        public ItemVentaInput(UUID productoId, BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal descuento, String tipoAfeccion) {
            this.productoId = productoId;
            this.cantidad = cantidad;
            this.precioUnitario = precioUnitario;
            this.descuento = descuento != null ? descuento : BigDecimal.ZERO;
            this.tipoAfeccion = tipoAfeccion != null ? tipoAfeccion : "10";
        }
    }

    // Método con @Transactional por modificar venta, detalles y reserva global de stock
    @Transactional
    public Venta registrarVenta(
        String numeroVenta,
        UUID clienteId,
        UUID proformaId,
        UUID usuarioId,
        String formaPago,
        List<ItemVentaInput> items
    ) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("La venta debe contener al menos un producto.");
        }

        if (ventaRepository.existsByNumeroVenta(numeroVenta)) {
            throw new IllegalArgumentException("Ya existe una venta registrada con el número: " + numeroVenta);
        }

        Cliente cliente = clienteRepository.findById(clienteId)
            .orElseThrow(() -> new IllegalArgumentException("Cliente no encontrado con ID: " + clienteId));

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con ID: " + usuarioId));

        Proforma proforma = null;
        if (proformaId != null) {
            proforma = proformaRepository.findById(proformaId)
                .orElseThrow(() -> new IllegalArgumentException("Proforma no encontrada con ID: " + proformaId));
            proforma.setEstado("APROBADA");
            proformaRepository.save(proforma);
        }

        Venta venta = new Venta();
        venta.setNumeroVenta(numeroVenta);
        venta.setCliente(cliente);
        venta.setProforma(proforma);
        venta.setUsuario(usuario);
        venta.setFechaVenta(LocalDateTime.now());
        venta.setFormaPago(formaPago);
        venta.setEstado("PENDIENTE_DESPACHO");

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuentoTotal = BigDecimal.ZERO;
        BigDecimal igvTotal = BigDecimal.ZERO;

        Venta ventaGuardada = ventaRepository.save(venta);

        for (ItemVentaInput item : items) {
            Producto producto = productoRepository.findById(item.productoId)
                .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con ID: " + item.productoId));

            // RN041, RN042: Validar disponibilidad real (físico - reservado - revisión)
            BigDecimal stockDisponible = producto.getStockFisico()
                .subtract(producto.getStockReservado())
                .subtract(producto.getStockRevision());

            if (stockDisponible.compareTo(item.cantidad) < 0) {
                throw new IllegalStateException("Stock disponible insuficiente (" + stockDisponible + ") para vender " + item.cantidad + " unidades del producto: " + producto.getNombre());
            }

            // RN051, RN052: Al confirmar la venta se reservan las cantidades a nivel global (NO baja el stock físico todavía)
            producto.setStockReservado(producto.getStockReservado().add(item.cantidad));
            productoRepository.save(producto);

            BigDecimal base = item.cantidad.multiply(item.precioUnitario).subtract(item.descuento);
            BigDecimal igv = base.multiply(new BigDecimal("0.18"));
            BigDecimal totalLinea = base.add(igv);

            DetalleVenta detalle = new DetalleVenta();
            detalle.setVenta(ventaGuardada);
            detalle.setProducto(producto);
            detalle.setCantidad(item.cantidad);
            detalle.setPrecioUnitario(item.precioUnitario);
            detalle.setDescuento(item.descuento);
            detalle.setTipoAfeccion(item.tipoAfeccion);
            detalle.setIgv(igv);
            detalle.setTotal(totalLinea);
            detalle.setCantidadDespachada(BigDecimal.ZERO); // RN055: inicia con 0 despachado

            detalleVentaRepository.save(detalle);

            subtotal = subtotal.add(item.cantidad.multiply(item.precioUnitario));
            descuentoTotal = descuentoTotal.add(item.descuento);
            igvTotal = igvTotal.add(igv);
        }

        ventaGuardada.setSubtotal(subtotal);
        ventaGuardada.setDescuento(descuentoTotal);
        ventaGuardada.setIgv(igvTotal);
        ventaGuardada.setImporteTotal(subtotal.subtract(descuentoTotal).add(igvTotal));

        return ventaRepository.save(ventaGuardada);
    }

    // Método con @Transactional por anular y liberar reservas de stock global
    @Transactional
    public void anularVenta(UUID ventaId, String motivo) {
        Venta venta = ventaRepository.findById(ventaId)
            .orElseThrow(() -> new IllegalArgumentException("Venta no encontrada con ID: " + ventaId));

        if ("ANULADA".equalsIgnoreCase(venta.getEstado())) {
            throw new IllegalStateException("La venta ya se encuentra anulada.");
        }

        List<DetalleVenta> detalles = detalleVentaRepository.findByVentaId(ventaId);

        // RN058 y RN059: Liberar reservas de productos que no han sido despachados
        for (DetalleVenta det : detalles) {
            BigDecimal cantidadNoDespachada = det.getCantidad().subtract(det.getCantidadDespachada());
            if (cantidadNoDespachada.compareTo(BigDecimal.ZERO) > 0) {
                Producto producto = det.getProducto();
                BigDecimal nuevoReservado = producto.getStockReservado().subtract(cantidadNoDespachada);
                producto.setStockReservado(nuevoReservado.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : nuevoReservado);
                productoRepository.save(producto);
            }
        }

        venta.setEstado("ANULADA");
        ventaRepository.save(venta);
    }

    public Venta obtenerPorId(UUID id) {
        return ventaRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Venta no encontrada con ID: " + id));
    }

    public Venta obtenerPorNumero(String numeroVenta) {
        return ventaRepository.findByNumeroVenta(numeroVenta)
            .orElseThrow(() -> new IllegalArgumentException("Venta no encontrada con número: " + numeroVenta));
    }

    public List<Venta> listarTodas() {
        return ventaRepository.findAll();
    }

    public List<Venta> listarPorCliente(UUID clienteId) {
        return ventaRepository.findByClienteId(clienteId);
    }

    public List<Venta> listarPorEstado(String estado) {
        return ventaRepository.findByEstado(estado);
    }

    public List<DetalleVenta> listarDetalles(UUID ventaId) {
        return detalleVentaRepository.findByVentaId(ventaId);
    }
}

