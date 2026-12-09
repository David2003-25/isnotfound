package com.bastard.isnotfound.service.compras;

import com.bastard.isnotfound.dto.compras.request.ItemPedidoRequest;
import com.bastard.isnotfound.dto.compras.request.RegistrarPedidoRequest;
import com.bastard.isnotfound.dto.compras.response.DetallePedidoResponse;
import com.bastard.isnotfound.dto.compras.response.PedidoResponse;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.ProductoProveedor;
import com.bastard.isnotfound.model.compras.DetallePedido;
import com.bastard.isnotfound.model.compras.Pedido;
import com.bastard.isnotfound.model.compras.Proveedor;
import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.enums.EstadoPedido;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.catalogo.ProductoProveedorRepository;
import com.bastard.isnotfound.repository.compras.DetallePedidoRepository;
import com.bastard.isnotfound.repository.compras.PedidoRepository;
import com.bastard.isnotfound.repository.compras.ProveedorRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.comun.CalculoImportesService;
import com.bastard.isnotfound.service.empresa.SerieService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final DetallePedidoRepository detallePedidoRepository;
    private final ProveedorRepository proveedorRepository;
    private final ProductoProveedorRepository productoProveedorRepository;
    private final SerieService serieService;
    private final UsuarioActualService usuarioActualService;
    private final CalculoImportesService calculoImportesService;
    private final AuditoriaService auditoriaService;
    private final FechaPeruService fechaPeruService;

    @Transactional
    public PedidoResponse registrarPedido(RegistrarPedidoRequest request) {
        if (request.items() == null || request.items().isEmpty()) {
            throw new ReglaNegocioException("El pedido debe contener al menos un producto");
        }

        Usuario usuario = usuarioActualService.obtenerUsuario();

        Proveedor proveedor = proveedorRepository.findById(request.proveedorId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Proveedor no encontrado con ID: " + request.proveedorId()));
        if (!Boolean.TRUE.equals(proveedor.getEstado())) {
            throw new ReglaNegocioException("El proveedor seleccionado está inactivo");
        }

        Serie serie = serieService.resolverSerie("PEDIDO", usuario.getSucursal().getId());
        Long correlativo = serieService.generarSiguienteCorrelativo(serie.getId(), "PEDIDO",
                usuario.getSucursal().getId());

        Pedido pedido = new Pedido();
        pedido.setUsuario(usuario);
        pedido.setProveedor(proveedor);
        pedido.setSerie(serie);
        pedido.setCorrelativo(correlativo);
        pedido.setFechaRegistro(fechaPeruService.ahora());
        pedido.setMoneda(request.moneda());
        pedido.setTasaImpuesto(BigDecimal.ZERO);
        pedido.setFechaEstimada(request.fechaEstimada());
        pedido.setEstado(EstadoPedido.REGISTRADO);

        Pedido pedidoGuardado = pedidoRepository.save(pedido);
        List<DetallePedido> detallesGuardados = new ArrayList<>();
        List<CalculoImportesService.ImporteLinea> lineasCalculadas = new ArrayList<>();

        for (ItemPedidoRequest item : request.items()) {
            ProductoProveedor pp = productoProveedorRepository.findById(item.productoProveedorId())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Asociación Producto-Proveedor no encontrada: " + item.productoProveedorId()));
            if (!pp.getProveedor().getId().equals(proveedor.getId())) {
                throw new ReglaNegocioException(
                        "La asociación Producto-Proveedor no corresponde al proveedor del pedido");
            }
            if (!Boolean.TRUE.equals(pp.getEstado()) || !Boolean.TRUE.equals(pp.getProducto().getEstado())) {
                throw new ReglaNegocioException("El producto o su asociación con el proveedor está inactiva");
            }

            var imp = calculoImportesService.calcularLinea(item.cantidad(), item.precioUnitario(), item.descuento(),
                    BigDecimal.ZERO);
            lineasCalculadas.add(imp);

            DetallePedido detalle = new DetallePedido();
            detalle.setPedido(pedidoGuardado);
            detalle.setProductoProveedor(pp);
            detalle.setCantidad(item.cantidad());
            detalle.setPrecioUnitario(item.precioUnitario());
            detalle.setDescuento(imp.descuento());
            detalle.setTotal(imp.neto());
            detallesGuardados.add(detallePedidoRepository.save(detalle));
        }

        var doc = calculoImportesService.sumarDocumento(lineasCalculadas, BigDecimal.ZERO);
        pedidoGuardado.setSubtotal(doc.subtotal());
        pedidoGuardado.setDescuentos(doc.descuento());
        pedidoGuardado.setIgv(doc.igv());
        pedidoGuardado.setOtrosCargos(doc.otrosCargos());
        pedidoGuardado.setImporteTotal(doc.total());
        pedidoGuardado = pedidoRepository.save(pedidoGuardado);

        auditoriaService.registrarEvento("COMPRAS", "REGISTRAR", "Pedido", pedidoGuardado.getId().toString(),
                "Pedido registrado: " + serie.getSerie() + "-" + String.format("%06d", correlativo));

        return convertirPedidoAResponse(pedidoGuardado, detallesGuardados);
    }

    @Transactional
    public void cancelarPedido(UUID pedidoId) {
        Pedido pedido = pedidoRepository.findByIdForUpdate(pedidoId)
                .filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado con ID: " + pedidoId));
        if (pedido.getEstado() != EstadoPedido.REGISTRADO) {
            throw new ReglaNegocioException("Solo se puede cancelar un pedido en estado REGISTRADO");
        }
        pedido.setEstado(EstadoPedido.CANCELADO);
        pedidoRepository.save(pedido);
        auditoriaService.registrarEvento("COMPRAS", "CANCELAR", "Pedido", pedidoId.toString(),
                "Pedido cancelado");
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> listarTodos() {
        return convertirListPedidosAResponse(
                pedidoRepository.findBySerieSucursalId(usuarioActualService.obtenerSucursalId()));
    }

    @Transactional(readOnly = true)
    public PedidoResponse obtenerPorId(UUID id) {
        Pedido pedido = pedidoRepository.findByIdAndSerieSucursalId(id, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado con ID: " + id));
        return convertirPedidoAResponse(pedido, detallePedidoRepository.findByPedidoId(id));
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> listarPorProveedor(UUID proveedorId) {
        return convertirListPedidosAResponse(pedidoRepository.findByProveedorId(proveedorId).stream()
                .filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId())).toList());
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> listarPorEstado(String estado) {
        EstadoPedido est = EstadoPedido.valueOf(estado.trim().toUpperCase());
        return convertirListPedidosAResponse(pedidoRepository.findByEstado(est).stream()
                .filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId())).toList());
    }

    @Transactional(readOnly = true)
    public List<DetallePedidoResponse> listarDetalles(UUID pedidoId) {
        pedidoRepository.findByIdAndSerieSucursalId(pedidoId, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Documento no encontrado"));
        return convertirListDetallesAResponse(detallePedidoRepository.findByPedidoId(pedidoId));
    }

    public PedidoResponse convertirPedidoAResponse(Pedido p, List<DetallePedido> detalles) {
        String numCompleto = p.getSerie().getSerie() + "-" + String.format("%06d", p.getCorrelativo());
        return new PedidoResponse(
                p.getId(),
                p.getUsuario().getId(),
                p.getUsuario().getNombre() + " " + p.getUsuario().getApellido(),
                p.getProveedor().getId(),
                p.getProveedor().getRazonSocial(),
                p.getSerie().getId(),
                p.getSerie().getSerie(),
                p.getCorrelativo(),
                numCompleto,
                p.getFechaRegistro(),
                p.getFechaEstimada(),
                p.getEstado(),
                p.getMoneda(),
                p.getTasaImpuesto(),
                p.getSubtotal(),
                p.getDescuentos(),
                p.getIgv(),
                p.getOtrosCargos(),
                p.getImporteTotal(),
                convertirListDetallesAResponse(detalles));
    }

    public List<PedidoResponse> convertirListPedidosAResponse(List<Pedido> pedidos) {
        return pedidos.stream()
                .map(p -> convertirPedidoAResponse(p, detallePedidoRepository.findByPedidoId(p.getId())))
                .toList();
    }

    public DetallePedidoResponse convertirDetallePedidoAResponse(DetallePedido d) {
        var prod = d.getProductoProveedor().getProducto();
        return new DetallePedidoResponse(
                d.getId(),
                d.getProductoProveedor().getId(),
                prod.getId(),
                prod.getCodigoProducto(),
                prod.getNombre(),
                prod.getUnidadMedida().getNombre(),
                d.getCantidad(),
                d.getPrecioUnitario(),
                d.getDescuento(),
                d.getTotal());
    }

    public List<DetallePedidoResponse> convertirListDetallesAResponse(List<DetallePedido> detalles) {
        return detalles.stream().map(this::convertirDetallePedidoAResponse).toList();
    }
}
