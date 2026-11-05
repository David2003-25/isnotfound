package com.bastard.isnotfound.service.ventas;

import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.model.ventas.Cliente;
import com.bastard.isnotfound.model.ventas.DetalleProforma;
import com.bastard.isnotfound.model.ventas.Proforma;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.repository.ventas.ClienteRepository;
import com.bastard.isnotfound.repository.ventas.DetalleProformaRepository;
import com.bastard.isnotfound.repository.ventas.ProformaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProformaService {

    private final ProformaRepository proformaRepository;
    private final DetalleProformaRepository detalleProformaRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoRepository productoRepository;

    public static class ItemProformaInput {
        public UUID productoId;
        public BigDecimal cantidad;
        public BigDecimal precioUnitario;
        public BigDecimal descuento;
        public String tipoAfeccion;

        public ItemProformaInput(UUID productoId, BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal descuento, String tipoAfeccion) {
            this.productoId = productoId;
            this.cantidad = cantidad;
            this.precioUnitario = precioUnitario;
            this.descuento = descuento != null ? descuento : BigDecimal.ZERO;
            this.tipoAfeccion = tipoAfeccion != null ? tipoAfeccion : "10";
        }
    }

    public Proforma crearProforma(
        UUID clienteId,
        UUID usuarioId,
        String serie,
        String numeroCorrelativo,
        LocalDate fechaVencimiento,
        String observaciones,
        List<ItemProformaInput> items
    ) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("La proforma debe incluir al menos un producto.");
        }

        Cliente cliente = clienteRepository.findById(clienteId)
            .orElseThrow(() -> new IllegalArgumentException("Cliente no encontrado con ID: " + clienteId));

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con ID: " + usuarioId));

        Proforma proforma = new Proforma();
        proforma.setCliente(cliente);
        proforma.setUsuario(usuario);
        proforma.setSerie(serie);
        proforma.setNumeroCorrelativo(numeroCorrelativo);
        proforma.setFechaProforma(LocalDate.now());
        proforma.setFechaVencimiento(fechaVencimiento);
        proforma.setEstado("VIGENTE");
        proforma.setObservaciones(observaciones);

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuentoTotal = BigDecimal.ZERO;
        BigDecimal igvTotal = BigDecimal.ZERO;

        Proforma proformaGuardada = proformaRepository.save(proforma);

        for (ItemProformaInput item : items) {
            Producto producto = productoRepository.findById(item.productoId)
                .orElseThrow(() -> new IllegalArgumentException("Producto no encontrado con ID: " + item.productoId));

            BigDecimal base = item.cantidad.multiply(item.precioUnitario).subtract(item.descuento);
            BigDecimal igv = base.multiply(new BigDecimal("0.18"));
            BigDecimal totalLinea = base.add(igv);

            DetalleProforma detalle = new DetalleProforma();
            detalle.setProforma(proformaGuardada);
            detalle.setProducto(producto);
            detalle.setCantidad(item.cantidad);
            detalle.setPrecioUnitario(item.precioUnitario);
            detalle.setDescuento(item.descuento);
            detalle.setTipoAfeccion(item.tipoAfeccion);
            detalle.setIgv(igv);
            detalle.setTotal(totalLinea);

            detalleProformaRepository.save(detalle);

            subtotal = subtotal.add(item.cantidad.multiply(item.precioUnitario));
            descuentoTotal = descuentoTotal.add(item.descuento);
            igvTotal = igvTotal.add(igv);
        }

        proformaGuardada.setSubtotal(subtotal);
        proformaGuardada.setDescuento(descuentoTotal);
        proformaGuardada.setIgv(igvTotal);
        proformaGuardada.setImporteTotal(subtotal.subtract(descuentoTotal).add(igvTotal));

        return proformaRepository.save(proformaGuardada);
    }

    public void cambiarEstado(UUID id, String nuevoEstado) {
        Proforma proforma = proformaRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Proforma no encontrada con ID: " + id));
        proforma.setEstado(nuevoEstado.toUpperCase().trim());
        proformaRepository.save(proforma);
    }

    public Proforma obtenerPorId(UUID id) {
        return proformaRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Proforma no encontrada con ID: " + id));
    }

    public List<Proforma> listarPorCliente(UUID clienteId) {
        return proformaRepository.findByClienteId(clienteId);
    }

    public List<Proforma> listarPorEstado(String estado) {
        return proformaRepository.findByEstado(estado);
    }

    public List<DetalleProforma> listarDetalles(UUID proformaId) {
        return detalleProformaRepository.findByProformaId(proformaId);
    }
}

