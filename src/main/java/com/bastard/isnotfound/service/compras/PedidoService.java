package com.bastard.isnotfound.service.compras;

import com.bastard.isnotfound.model.catalogo.ProductoPresentacion;
import com.bastard.isnotfound.model.catalogo.ProductoProveedor;
import com.bastard.isnotfound.model.compras.DetallePedido;
import com.bastard.isnotfound.model.compras.Pedido;
import com.bastard.isnotfound.model.compras.Proveedor;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.catalogo.ProductoPresentacionRepository;
import com.bastard.isnotfound.repository.catalogo.ProductoProveedorRepository;
import com.bastard.isnotfound.repository.compras.CompraRepository;
import com.bastard.isnotfound.repository.compras.DetallePedidoRepository;
import com.bastard.isnotfound.repository.compras.PedidoRepository;
import com.bastard.isnotfound.repository.compras.ProveedorRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final DetallePedidoRepository detallePedidoRepository;
    private final ProveedorRepository proveedorRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoProveedorRepository productoProveedorRepository;
    private final ProductoPresentacionRepository productoPresentacionRepository;
    private final CompraRepository compraRepository;

    public static class ItemPedidoInput {
        public UUID productoProveedorId;
        public UUID productoPresentacionId;
        public BigDecimal cantidad;
        public BigDecimal precioUnitario;
        public BigDecimal descuento;

        public ItemPedidoInput(UUID productoProveedorId, UUID productoPresentacionId, BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal descuento) {
            this.productoProveedorId = productoProveedorId;
            this.productoPresentacionId = productoPresentacionId;
            this.cantidad = cantidad;
            this.precioUnitario = precioUnitario;
            this.descuento = descuento != null ? descuento : BigDecimal.ZERO;
        }
    }

    public Pedido registrarPedido(
        UUID usuarioId,
        UUID proveedorId,
        String serie,
        String correlativo,
        String moneda,
        LocalDate fechaEstimada,
        List<ItemPedidoInput> items
    ) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("El pedido debe contener al menos un producto.");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con ID: " + usuarioId));

        Proveedor proveedor = proveedorRepository.findById(proveedorId)
            .orElseThrow(() -> new IllegalArgumentException("Proveedor no encontrado con ID: " + proveedorId));

        Pedido pedido = new Pedido();
        pedido.setUsuario(usuario);
        pedido.setProveedor(proveedor);
        pedido.setSerie(serie);
        pedido.setCorrelativo(correlativo);
        pedido.setFechaRegistro(LocalDateTime.now());
        pedido.setMoneda(moneda != null ? moneda.toUpperCase().trim() : "PEN");
        pedido.setFechaEstimada(fechaEstimada);
        pedido.setEstado("REGISTRADO");

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuentos = BigDecimal.ZERO;

        Pedido pedidoGuardado = pedidoRepository.save(pedido);

        for (ItemPedidoInput item : items) {
            ProductoProveedor pp = productoProveedorRepository.findById(item.productoProveedorId)
                .orElseThrow(() -> new IllegalArgumentException("Asociación Producto-Proveedor no encontrada con ID: " + item.productoProveedorId));

            ProductoPresentacion pres = null;
            if (item.productoPresentacionId != null) {
                pres = productoPresentacionRepository.findById(item.productoPresentacionId).orElse(null);
            }

            BigDecimal totalLinea = item.cantidad.multiply(item.precioUnitario).subtract(item.descuento);

            DetallePedido detalle = new DetallePedido();
            detalle.setPedido(pedidoGuardado);
            detalle.setProductoProveedor(pp);
            detalle.setProductoPresentacion(pres);
            detalle.setCantidad(item.cantidad);
            detalle.setPrecioUnitario(item.precioUnitario);
            detalle.setDescuento(item.descuento);
            detalle.setTotal(totalLinea);

            detallePedidoRepository.save(detalle);

            subtotal = subtotal.add(item.cantidad.multiply(item.precioUnitario));
            descuentos = descuentos.add(item.descuento);
        }

        BigDecimal base = subtotal.subtract(descuentos);
        BigDecimal igv = base.multiply(new BigDecimal("0.18"));
        BigDecimal importeTotal = base.add(igv);

        pedidoGuardado.setSubtotal(subtotal);
        pedidoGuardado.setDescuentos(descuentos);
        pedidoGuardado.setIgv(igv);
        pedidoGuardado.setImporteTotal(importeTotal);

        return pedidoRepository.save(pedidoGuardado);
    }

    public void cancelarPedido(UUID pedidoId) {
        if (compraRepository.existsByPedidoId(pedidoId)) {
            throw new IllegalStateException("No se puede cancelar un pedido que ya cuenta con una compra registrada.");
        }
        Pedido pedido = pedidoRepository.findById(pedidoId)
            .orElseThrow(() -> new IllegalArgumentException("Pedido no encontrado con ID: " + pedidoId));
        pedido.setEstado("CANCELADO");
        pedidoRepository.save(pedido);
    }

    public Pedido obtenerPorId(UUID id) {
        return pedidoRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Pedido no encontrado con ID: " + id));
    }

    public List<Pedido> listarPorProveedor(UUID proveedorId) {
        return pedidoRepository.findByProveedorId(proveedorId);
    }

    public List<Pedido> listarPorEstado(String estado) {
        return pedidoRepository.findByEstado(estado);
    }

    public List<DetallePedido> listarDetalles(UUID pedidoId) {
        return detallePedidoRepository.findByPedidoId(pedidoId);
    }
}

