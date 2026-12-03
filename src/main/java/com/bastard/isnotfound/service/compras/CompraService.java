package com.bastard.isnotfound.service.compras;

import com.bastard.isnotfound.dto.compras.request.DistribucionAlmacenRequest;
import com.bastard.isnotfound.dto.compras.request.ItemCompraRequest;
import com.bastard.isnotfound.dto.compras.request.RegistrarCompraRequest;
import com.bastard.isnotfound.dto.compras.response.CompraResponse;
import com.bastard.isnotfound.dto.compras.response.DetalleCompraResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.catalogo.ProductoProveedor;
import com.bastard.isnotfound.model.compras.Compra;
import com.bastard.isnotfound.model.compras.DetalleCompra;
import com.bastard.isnotfound.model.compras.Pedido;
import com.bastard.isnotfound.model.compras.Proveedor;
import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.enums.EstadoPedido;
import com.bastard.isnotfound.model.inventario.Almacen;
import com.bastard.isnotfound.model.inventario.MovimientoInventario;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.catalogo.ProductoProveedorRepository;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.compras.CompraRepository;
import com.bastard.isnotfound.repository.compras.DetalleCompraRepository;
import com.bastard.isnotfound.repository.compras.PedidoRepository;
import com.bastard.isnotfound.repository.compras.ProveedorRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.inventario.MovimientoInventarioRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;
import com.bastard.isnotfound.service.comun.CalculoImportesService;
import com.bastard.isnotfound.service.empresa.SerieService;
import com.bastard.isnotfound.service.inventario.InventarioService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CompraService {

    private final CompraRepository compraRepository;
    private final DetalleCompraRepository detalleCompraRepository;
    private final PedidoRepository pedidoRepository;
    private final ProveedorRepository proveedorRepository;
    private final ProductoProveedorRepository productoProveedorRepository;
    private final ProductoRepository productoRepository;
    private final AlmacenRepository almacenRepository;
    private final SucursalRepository sucursalRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;
    private final InventarioService inventarioService;
    private final SerieService serieService;
    private final UsuarioActualService usuarioActualService;
    private final CalculoImportesService calculoImportesService;
    private final AuditoriaService auditoriaService;
    private final FechaPeruService fechaPeruService;

    @Transactional
    public CompraResponse registrarCompra(RegistrarCompraRequest request) {
        if (request.items() == null || request.items().isEmpty()) {
            throw new ReglaNegocioException("La compra debe contener al menos un producto");
        }

        Usuario usuario = usuarioActualService.obtenerUsuario();
        if (usuario.getSucursal() == null) {
            throw new ReglaNegocioException("El usuario no tiene una sucursal asignada");
        }
        UUID sucursalEmisoraId = usuario.getSucursal().getId();
        BigDecimal tasa = calculoImportesService.validarTasaImpuesto(request.tasaImpuesto());

        Proveedor proveedor = proveedorRepository.findById(request.proveedorId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Proveedor no encontrado con ID: " + request.proveedorId()));
        if (!Boolean.TRUE.equals(proveedor.getEstado())) {
            throw new ReglaNegocioException("El proveedor seleccionado está inactivo");
        }

        Pedido pedido = null;
        if (request.pedidoId() != null) {
            pedido = pedidoRepository.findByIdForUpdate(request.pedidoId()).filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                    .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado con ID: " + request.pedidoId()));
            if (pedido.getEstado() != EstadoPedido.REGISTRADO) {
                throw new ReglaNegocioException("Solo se puede generar compra desde un pedido en estado REGISTRADO");
            }
            if (!pedido.getProveedor().getId().equals(proveedor.getId())) {
                throw new ReglaNegocioException("El proveedor de la compra debe coincidir con el del pedido");
            }
            if (compraRepository.existsByPedidoId(pedido.getId())) {
                throw new RecursoDuplicadoException("El pedido ya fue atendido por otra compra");
            }
        }

        record LineaCompraPreparada(
                ProductoProveedor pp,
                UUID productoId,
                BigDecimal cantidad,
                BigDecimal precioUnitario,
                CalculoImportesService.ImporteLinea importes,
                List<DistribucionAlmacenRequest> distribuciones
        ) {}

        List<LineaCompraPreparada> lineasPreparadas = new ArrayList<>();
        List<CalculoImportesService.ImporteLinea> lineasCalculadas = new ArrayList<>();
        Set<UUID> productoIds = new TreeSet<>();
        Set<UUID> almacenIds = new TreeSet<>();

        for (ItemCompraRequest item : request.items()) {
            ProductoProveedor pp = productoProveedorRepository.findById(item.productoProveedorId())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Asociación Producto-Proveedor no encontrada: " + item.productoProveedorId()));
            if (!pp.getProveedor().getId().equals(proveedor.getId())) {
                throw new ReglaNegocioException("La asociación Producto-Proveedor no corresponde al proveedor de la compra");
            }
            if (!Boolean.TRUE.equals(pp.getEstado())) {
                throw new ReglaNegocioException("La asociación Producto-Proveedor está inactiva");
            }

            UUID prodId = pp.getProducto().getId();
            if (item.distribuciones() == null || item.distribuciones().isEmpty()) {
                throw new ReglaNegocioException(
                        "Debe especificar la distribución por almacén para: " + pp.getProducto().getNombre());
            }

            var imp = calculoImportesService.calcularLinea(
                    item.cantidad(), item.precioUnitario(), item.descuento(), tasa);

            Set<UUID> almacenesVistos = new HashSet<>();
            BigDecimal sumaDistribuida = BigDecimal.ZERO;
            for (DistribucionAlmacenRequest dist : item.distribuciones()) {
                if (dist.cantidad() == null || dist.cantidad().compareTo(BigDecimal.ZERO) <= 0) {
                    throw new ReglaNegocioException("Las cantidades distribuidas deben ser mayores a cero");
                }
                if (dist.almacenId() == null) {
                    throw new ReglaNegocioException("Debe indicar el almacén de la distribución");
                }
                calculoImportesService.validarEscala(dist.cantidad(), 3, "cantidad distribuida");
                if (!almacenesVistos.add(dist.almacenId())) {
                    throw new ReglaNegocioException("No se puede repetir el mismo almacén dentro de la misma línea");
                }
                almacenIds.add(dist.almacenId());
                sumaDistribuida = sumaDistribuida.add(dist.cantidad());
            }
            if (sumaDistribuida.compareTo(item.cantidad()) != 0) {
                throw new ReglaNegocioException("La suma de distribuciones (" + sumaDistribuida
                        + ") debe coincidir exactamente con la cantidad comprada (" + item.cantidad() + ")");
            }

            productoIds.add(prodId);
            lineasCalculadas.add(imp);
            lineasPreparadas.add(new LineaCompraPreparada(
                    pp, prodId, item.cantidad(), item.precioUnitario(), imp, item.distribuciones()));
        }

        // Bloqueo determinístico: Pedido -> Producto -> Sucursal -> Almacen -> ProductoAlmacen -> Serie
        for (UUID prodId : productoIds) {
            Producto producto = productoRepository.findByIdForUpdate(prodId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado con ID: " + prodId));
            if (!Boolean.TRUE.equals(producto.getEstado())) {
                throw new ReglaNegocioException("El producto está inactivo: " + producto.getNombre());
            }
        }

        // Consultar solo los identificadores, sin cargar almacenes antes del bloqueo.
        Set<UUID> sucursalIds = new TreeSet<>();
        sucursalIds.add(sucursalEmisoraId);
        for (UUID almId : almacenIds) {
            UUID sucId = almacenRepository.findSucursalIdByAlmacenId(almId)
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Almacén no encontrado con ID: " + almId));
            usuarioActualService.validarSucursal(sucId);
        sucursalIds.add(sucId);
        }

        // Bloquear todas las sucursales antes de cualquier almacén.
        for (UUID sucId : sucursalIds) {
            Sucursal sucursal = sucursalRepository.findByIdForUpdate(sucId)
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Sucursal no encontrada con ID: " + sucId));
            if (!Boolean.TRUE.equals(sucursal.getEstado())) {
                throw new ReglaNegocioException("La sucursal no está activa: " + sucursal.getNombre());
            }
        }

        for (UUID almId : almacenIds) {
            Almacen almacen = almacenRepository.findByIdForUpdate(almId)
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Almacén no encontrado con ID: " + almId));
            if (!Boolean.TRUE.equals(almacen.getEstado())) {
                throw new ReglaNegocioException("El almacén no está activo: " + almacen.getCodigo());
            }
        }

        record ParAlmacenProducto(UUID almacenId, UUID productoId) implements Comparable<ParAlmacenProducto> {
            @Override
            public int compareTo(ParAlmacenProducto o) {
                int c = this.almacenId.compareTo(o.almacenId);
                return c != 0 ? c : this.productoId.compareTo(o.productoId);
            }
        }
        Set<ParAlmacenProducto> pares = new TreeSet<>();
        for (LineaCompraPreparada linea : lineasPreparadas) {
            for (DistribucionAlmacenRequest dist : linea.distribuciones()) {
                pares.add(new ParAlmacenProducto(dist.almacenId(), linea.productoId()));
            }
        }
        for (ParAlmacenProducto par : pares) {
            inventarioService.obtenerOCrearProductoAlmacen(par.almacenId(), par.productoId());
        }

        Serie serie = serieService.resolverSerie("COMPRA", sucursalEmisoraId);
        Long correlativo = serieService.generarSiguienteCorrelativo(serie.getId(), "COMPRA", sucursalEmisoraId);

        var doc = calculoImportesService.sumarDocumento(lineasCalculadas, request.otrosCargos());

        Compra compra = new Compra();
        compra.setUsuario(usuario);
        compra.setPedido(pedido);
        compra.setProveedor(proveedor);
        compra.setSerie(serie);
        compra.setCorrelativo(correlativo);
        compra.setFechaRegistro(fechaPeruService.ahora());
        compra.setMoneda(request.moneda());
        compra.setTasaImpuesto(tasa);
        compra.setSubtotal(doc.subtotal());
        compra.setDescuentos(doc.descuento());
        compra.setIgv(doc.igv());
        compra.setOtrosCargos(doc.otrosCargos());
        compra.setImporteTotal(doc.total());

        Compra compraGuardada = compraRepository.save(compra);
        List<DetalleCompra> detallesGuardados = new ArrayList<>();
        String numDoc = serie.getSerie() + "-" + String.format("%06d", correlativo);

        for (LineaCompraPreparada linea : lineasPreparadas) {
            DetalleCompra detalle = new DetalleCompra();
            detalle.setCompra(compraGuardada);
            detalle.setProductoProveedor(linea.pp());
            detalle.setCantidad(linea.cantidad());
            detalle.setPrecioUnitario(linea.precioUnitario());
            detalle.setDescuento(linea.importes().descuento());
            detalle.setTotal(linea.importes().neto());
            detallesGuardados.add(detalleCompraRepository.save(detalle));

            for (DistribucionAlmacenRequest dist : linea.distribuciones()) {
                inventarioService.entradaCompra(
                        dist.almacenId(),
                        linea.productoId(),
                        dist.cantidad(),
                        compraGuardada.getId(),
                        usuario,
                        "Ingreso por Compra " + numDoc
                );
            }
        }

        if (pedido != null) {
            pedido.setEstado(EstadoPedido.ATENDIDO);
            pedidoRepository.save(pedido);
        }

        auditoriaService.registrarEvento("COMPRAS", "REGISTRAR", "Compra", compraGuardada.getId().toString(),
                "Compra registrada: " + serie.getSerie() + "-" + String.format("%06d", correlativo));

        return convertirCompraAResponse(compraGuardada, detallesGuardados);
    }

    @Transactional(readOnly = true)
    public CompraResponse obtenerPorId(UUID id) {
        Compra compra = compraRepository.findByIdAndSerieSucursalId(id, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Compra no encontrada con ID: " + id));
        return convertirCompraAResponse(compra, detalleCompraRepository.findByCompraId(id));
    }

    @Transactional(readOnly = true)
    public List<CompraResponse> listarTodas() {
        return convertirListComprasAResponse(compraRepository.findBySerieSucursalId(usuarioActualService.obtenerSucursalId()));
    }

    @Transactional(readOnly = true)
    public List<CompraResponse> listarPorProveedor(UUID proveedorId) {
        return convertirListComprasAResponse(compraRepository.findByProveedorId(proveedorId).stream().filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId())).toList());
    }

    @Transactional(readOnly = true)
    public List<DetalleCompraResponse> listarDetalles(UUID compraId) {
        compraRepository.findByIdAndSerieSucursalId(compraId, usuarioActualService.obtenerSucursalId()).orElseThrow(() -> new RecursoNoEncontradoException("Documento no encontrado"));
        return convertirListDetallesAResponse(detalleCompraRepository.findByCompraId(compraId));
    }

    public CompraResponse convertirCompraAResponse(Compra c, List<DetalleCompra> detalles) {
        String numCompleto = c.getSerie().getSerie() + "-" + String.format("%06d", c.getCorrelativo());

        List<MovimientoInventario> movs = movimientoInventarioRepository.findByDocumentoOrigenId(c.getId());
        Map<String, CompraResponse.DistribucionProductoResponse> agrupado = new LinkedHashMap<>();
        for (MovimientoInventario m : movs) {
            if ("COMPRA".equals(m.getOrigenTipo())) {
                UUID prodId = m.getProductoAlmacen().getProducto().getId();
                UUID almId = m.getProductoAlmacen().getAlmacen().getId();
                String key = prodId + "_" + almId;
                agrupado.merge(key,
                        new CompraResponse.DistribucionProductoResponse(prodId, almId, m.getProductoAlmacen().getAlmacen().getCodigo(), m.getCantidad()),
                        (prev, curr) -> new CompraResponse.DistribucionProductoResponse(prodId, almId, prev.almacenCodigo(), prev.cantidad().add(curr.cantidad())));
            }
        }

        return new CompraResponse(
                c.getId(),
                c.getUsuario().getId(),
                c.getUsuario().getNombre() + " " + c.getUsuario().getApellido(),
                c.getPedido() != null ? c.getPedido().getId() : null,
                c.getProveedor().getId(),
                c.getProveedor().getRazonSocial(),
                c.getSerie().getId(),
                c.getSerie().getSerie(),
                c.getCorrelativo(),
                numCompleto,
                c.getFechaRegistro(),
                c.getMoneda(),
                c.getTasaImpuesto(),
                c.getSubtotal(),
                c.getDescuentos(),
                c.getIgv(),
                c.getOtrosCargos(),
                c.getImporteTotal(),
                convertirListDetallesAResponse(detalles),
                new ArrayList<>(agrupado.values())
        );
    }

    public List<CompraResponse> convertirListComprasAResponse(List<Compra> compras) {
        return compras.stream()
                .map(c -> convertirCompraAResponse(c, detalleCompraRepository.findByCompraId(c.getId())))
                .toList();
    }

    public DetalleCompraResponse convertirDetalleCompraAResponse(DetalleCompra d) {
        var prod = d.getProductoProveedor().getProducto();
        return new DetalleCompraResponse(
                d.getId(),
                d.getProductoProveedor().getId(),
                prod.getId(),
                prod.getCodigoProducto(),
                prod.getNombre(),
                prod.getUnidadMedida().getNombre(),
                d.getCantidad(),
                d.getPrecioUnitario(),
                d.getDescuento(),
                d.getTotal()
        );
    }

    public List<DetalleCompraResponse> convertirListDetallesAResponse(List<DetalleCompra> detalles) {
        return detalles.stream().map(this::convertirDetalleCompraAResponse).toList();
    }
}
