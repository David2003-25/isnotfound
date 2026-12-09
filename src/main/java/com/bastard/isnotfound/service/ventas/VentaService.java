package com.bastard.isnotfound.service.ventas;

import com.bastard.isnotfound.dto.facturacion.response.ComprobanteResponse;
import com.bastard.isnotfound.dto.ventas.request.ItemVentaRequest;
import com.bastard.isnotfound.dto.ventas.request.RegistrarVentaRequest;
import com.bastard.isnotfound.dto.ventas.response.DetalleVentaResponse;
import com.bastard.isnotfound.dto.ventas.response.VentaLogisticaResponse;
import com.bastard.isnotfound.dto.ventas.response.VentaLogisticaResponse.DetalleVentaLogisticaResponse;
import com.bastard.isnotfound.dto.ventas.response.VentaResponse;
import com.bastard.isnotfound.dto.ventas.response.VentaResponse.DocumentoResumenResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.enums.EstadoDespacho;
import com.bastard.isnotfound.model.enums.EstadoProforma;
import com.bastard.isnotfound.model.enums.TipoDocumento;
import com.bastard.isnotfound.model.facturacion.Comprobante;
import com.bastard.isnotfound.model.logistica.Devolucion;
import com.bastard.isnotfound.model.logistica.GuiaRemision;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.model.ventas.Cliente;
import com.bastard.isnotfound.model.ventas.DetalleVenta;
import com.bastard.isnotfound.model.ventas.DetalleProforma;
import com.bastard.isnotfound.model.ventas.Proforma;
import com.bastard.isnotfound.model.ventas.Venta;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.facturacion.ComprobanteRepository;
import com.bastard.isnotfound.repository.logistica.DevolucionRepository;
import com.bastard.isnotfound.repository.logistica.GuiaRemisionRepository;
import com.bastard.isnotfound.repository.ventas.ClienteRepository;
import com.bastard.isnotfound.repository.ventas.DetalleVentaRepository;
import com.bastard.isnotfound.repository.ventas.DetalleProformaRepository;
import com.bastard.isnotfound.repository.ventas.ProformaRepository;
import com.bastard.isnotfound.repository.ventas.VentaRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.comun.CalculoImportesService;
import com.bastard.isnotfound.service.comun.CalculoImportesService.ImporteLinea;
import com.bastard.isnotfound.service.comun.CalculoImportesService.ImportesDocumento;
import com.bastard.isnotfound.service.empresa.SerieService;
import com.bastard.isnotfound.service.facturacion.ComprobanteService;
import com.bastard.isnotfound.service.inventario.InventarioService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;
import com.bastard.isnotfound.service.ventas.SaldoVentaService.SaldoDetalleVenta;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
public class VentaService {

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final ProformaRepository proformaRepository;
    private final DetalleProformaRepository detalleProformaRepository;
    private final ClienteRepository clienteRepository;
    private final ProductoRepository productoRepository;
    private final SucursalRepository sucursalRepository;
    private final ComprobanteRepository comprobanteRepository;
    private final GuiaRemisionRepository guiaRemisionRepository;
    private final DevolucionRepository devolucionRepository;
    private final InventarioService inventarioService;
    private final ComprobanteService comprobanteService;
    private final SerieService serieService;
    private final UsuarioActualService usuarioActualService;
    private final CalculoImportesService calculoImportesService;
    private final SaldoVentaService saldoVentaService;
    private final AuditoriaService auditoriaService;
    private final FechaPeruService fechaPeruService;

    @Transactional
    public VentaResponse registrarVenta(RegistrarVentaRequest request) {
        if (request.items() == null || request.items().isEmpty()) {
            throw new ReglaNegocioException("La venta debe contener al menos un producto");
        }

        Usuario usuario = usuarioActualService.obtenerUsuario();
        if (!Boolean.TRUE.equals(usuario.getEstado())) {
            throw new ReglaNegocioException("El usuario autenticado está inactivo");
        }
        UUID sucursalId = usuario.getSucursal().getId();

        Cliente cliente = clienteRepository.findById(request.clienteId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Cliente no encontrado con ID: " + request.clienteId()));
        if (!Boolean.TRUE.equals(cliente.getEstado())) {
            throw new ReglaNegocioException("No se puede registrar una venta para un cliente inactivo");
        }

        // Orden 1: Documento origen (Proforma si existe)
        Proforma proforma = null;
        if (request.proformaId() != null) {
            proforma = proformaRepository.findByIdForUpdate(request.proformaId()).filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Proforma no encontrada con ID: " + request.proformaId()));
            if (proforma.getEstado() != EstadoProforma.VIGENTE) {
                throw new ReglaNegocioException(
                        "Solo se puede generar una venta desde una proforma en estado VIGENTE");
            }
            if (proforma.getFechaVencimiento() != null
                    && proforma.getFechaVencimiento().isBefore(fechaPeruService.hoy())) {
                throw new ReglaNegocioException("La proforma se encuentra vencida");
            }
            if (ventaRepository.existsByProformaId(proforma.getId())) {
                throw new RecursoDuplicadoException("La proforma ya fue convertida en una venta");
            }
            if (!proforma.getCliente().getId().equals(cliente.getId())) {
                throw new ReglaNegocioException("El cliente de la venta debe coincidir con el de la proforma");
            }
        }

        // Agrupar cantidades antes de adquirir los bloqueos.
        Map<UUID, BigDecimal> cantidadesPorProducto = new TreeMap<>();
        for (ItemVentaRequest item : request.items()) {
            if (item.cantidad() == null || item.cantidad().signum() <= 0) {
                throw new ReglaNegocioException("La cantidad debe ser mayor a cero");
            }
            calculoImportesService.validarEscala(item.cantidad(), 3, "cantidad");
            cantidadesPorProducto.merge(item.productoId(), item.cantidad(), BigDecimal::add);
        }

        // Orden 2: Productos ordenados por UUID
        Map<UUID, Producto> productosBloqueados = new HashMap<>();
        for (var entry : cantidadesPorProducto.entrySet()) {
            Producto producto = productoRepository.findByIdForUpdate(entry.getKey())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Producto no encontrado con ID: " + entry.getKey()));
            if (!Boolean.TRUE.equals(producto.getEstado())) {
                throw new ReglaNegocioException("El producto está inactivo: " + producto.getNombre());
            }
            BigDecimal disponible = inventarioService.calcularStockDisponibleSucursal(producto);
            if (disponible.compareTo(entry.getValue()) < 0) {
                throw new ReglaNegocioException("Stock disponible insuficiente para el producto: " + producto.getNombre());
            }
            productosBloqueados.put(producto.getId(), producto);
        }

        // Comparar la afectación histórica con la vigente antes de cualquier mutación.
        if (proforma != null) {
            validarAfectacionTributariaProforma(proforma, productosBloqueados);
        }

        List<ImporteLinea> importesLineas = new ArrayList<>();
        for (ItemVentaRequest item : request.items()) {
            Producto producto = productosBloqueados.get(item.productoId());
            String tipoAfeccion = producto.getTipoAfectacionIgv().getCodigoSunat();
            BigDecimal tasa = calculoImportesService.tasaPorAfeccion(tipoAfeccion);
            importesLineas.add(calculoImportesService.calcularLinea(
                    item.cantidad(), item.precioUnitario(), item.descuento(), tasa));
        }
        ImportesDocumento totales = calculoImportesService.sumarDocumento(
                importesLineas, BigDecimal.ZERO);

        // Orden 3: Sucursal emisora
        Sucursal sucursal = sucursalRepository.findByIdForUpdate(sucursalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada"));
        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException("La sucursal emisora está inactiva");
        }

        // Orden 4: Series involucradas (ambas obligatorias, bloqueadas en orden UUID)
        Serie candVenta = serieService.resolverSerie(
                TipoDocumento.VENTA.name(), sucursalId);
        Serie candFactura = serieService.resolverSerie(
                TipoDocumento.FACTURA.name(), sucursalId);
        serieService.bloquearSeriesOrdenadas(List.of(candVenta.getId(), candFactura.getId()));

        Long correlativo = serieService.generarSiguienteCorrelativo(
                candVenta.getId(), TipoDocumento.VENTA.name(), sucursalId);

        // Orden 5: Reservar stock agrupado, guardar venta, detalles y emitir factura obligatoria
        for (var entry : cantidadesPorProducto.entrySet()) {
            inventarioService.reservarVenta(productosBloqueados.get(entry.getKey()), entry.getValue());
        }

        if (proforma != null) {
            proforma.setEstado(EstadoProforma.ATENDIDA);
            proformaRepository.save(proforma);
        }

        Venta venta = new Venta();
        venta.setSerie(candVenta);
        venta.setCorrelativo(correlativo);
        venta.setCliente(cliente);
        venta.setProforma(proforma);
        venta.setUsuario(usuario);
        venta.setFechaVenta(fechaPeruService.ahora());
        venta.setMoneda(request.moneda());
        venta.setFormaPago(request.formaPago());
        venta.setSubtotal(totales.subtotal());
        venta.setDescuento(totales.descuento());
        venta.setOtrosCargos(totales.otrosCargos());
        venta.setIgv(totales.igv());
        venta.setImporteTotal(totales.total());
        Venta ventaGuardada = ventaRepository.save(venta);

        List<DetalleVenta> detallesGuardados = new ArrayList<>();
        for (int i = 0; i < request.items().size(); i++) {
            ItemVentaRequest item = request.items().get(i);
            ImporteLinea linea = importesLineas.get(i);
            Producto producto = productosBloqueados.get(item.productoId());

            DetalleVenta detalle = new DetalleVenta();
            detalle.setVenta(ventaGuardada);
            detalle.setProducto(producto);
            detalle.setCantidad(item.cantidad());
            detalle.setPrecioUnitario(item.precioUnitario());
            detalle.setDescuento(linea.descuento());
            detalle.setTipoAfeccion(producto.getTipoAfectacionIgv().getCodigoSunat());
            detalle.setIgv(linea.igv());
            detalle.setTotal(linea.total());
            detallesGuardados.add(detalleVentaRepository.save(detalle));
        }

        ComprobanteResponse facturaEmitida = comprobanteService.emitirFacturaPorVenta(
                ventaGuardada, detallesGuardados, candFactura, usuario);
        if (facturaEmitida == null || facturaEmitida.id() == null) {
            throw new ReglaNegocioException("No se pudo emitir la factura obligatoria asociada a la venta");
        }

        String numeroCompleto = formatearNumero(candVenta, correlativo);
        auditoriaService.registrarEvento(
                "VENTAS", "CREAR", "VENTA", ventaGuardada.getId().toString(),
                "Venta registrada " + numeroCompleto + " con factura " + facturaEmitida.numeroCompleto());

        return mapearVentaResponse(ventaGuardada, null);
    }

    private void validarAfectacionTributariaProforma(
            Proforma proforma,
            Map<UUID, Producto> productosBloqueados) {

        if (proforma == null) {
            return;
        }

        List<DetalleProforma> detalles =
                detalleProformaRepository.findByProformaId(proforma.getId());

        for (DetalleProforma detalle : detalles) {
            Producto producto = productosBloqueados.get(
                    detalle.getProducto().getId());

            if (producto == null) {
                continue;
            }

            String afectacionOriginal = detalle.getTipoAfeccion();
            String afectacionActual = producto.getTipoAfectacionIgv().getCodigoSunat();

            if (!Objects.equals(afectacionOriginal, afectacionActual)) {
                throw new ReglaNegocioException(
                        "La afectación tributaria del producto "
                        + producto.getNombre()
                        + " ha cambiado desde la creación de la proforma. "
                        + "Debe generar una proforma actualizada.");
            }
        }
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarTodas() {
        List<Venta> ventas = ventaRepository.findBySerieSucursalId(usuarioActualService.obtenerSucursalId());
        Map<UUID, Map<UUID, SaldoDetalleVenta>> saldosBatch = saldoVentaService.consultarSaldos(
                ventas.stream().map(Venta::getId).toList());
        return ventas.stream()
                .map(v -> mapearVentaResponse(v, saldosBatch.get(v.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public VentaResponse obtenerPorId(UUID id) {
        Venta venta = ventaRepository.findByIdAndSerieSucursalId(id, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Venta no encontrada con ID: " + id));
        return mapearVentaResponse(venta, null);
    }

    @Transactional(readOnly = true)
    public VentaResponse obtenerPorNumero(String numero) {
        if (numero == null || !numero.contains("-")) {
            throw new ReglaNegocioException("Formato de número de venta inválido. Use SERIE-CORRELATIVO");
        }
        String[] partes = numero.trim().split("-", 2);
        String serie = partes[0].trim();
        long correlativo;
        try {
            correlativo = Long.parseLong(partes[1].trim());
        } catch (NumberFormatException ex) {
            throw new ReglaNegocioException("Correlativo inválido en número de venta: " + numero);
        }
        Venta venta = ventaRepository.findBySerieYCorrelativo(serie, correlativo).filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("Venta no encontrada: " + numero));
        return mapearVentaResponse(venta, null);
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorCliente(UUID clienteId) {
        List<Venta> ventas = ventaRepository.findByClienteId(clienteId).stream().filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId())).toList();
        Map<UUID, Map<UUID, SaldoDetalleVenta>> saldosBatch = saldoVentaService.consultarSaldos(
                ventas.stream().map(Venta::getId).toList());
        return ventas.stream()
                .map(v -> mapearVentaResponse(v, saldosBatch.get(v.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorEstado(String estadoTexto) {
        EstadoDespacho estadoBuscado;
        try {
            estadoBuscado = EstadoDespacho.valueOf(estadoTexto.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ReglaNegocioException("Estado de venta/despacho inválido: " + estadoTexto);
        }
        return listarTodas().stream()
                .filter(v -> v.estado() == estadoBuscado)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DetalleVentaResponse> listarDetalles(UUID ventaId) {
        ventaRepository.findByIdAndSerieSucursalId(ventaId, usuarioActualService.obtenerSucursalId()).orElseThrow(() -> new RecursoNoEncontradoException("Documento no encontrado"));
        if (!ventaRepository.existsById(ventaId)) {
            throw new RecursoNoEncontradoException("Venta no encontrada con ID: " + ventaId);
        }
        Map<UUID, SaldoDetalleVenta> saldos = saldoVentaService.consultarSaldos(ventaId);
        return detalleVentaRepository.findByVentaId(ventaId).stream()
                .map(d -> mapearDetalleResponse(d, saldos.get(d.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VentaLogisticaResponse> listarPendientesDespacho() {
        List<Venta> ventas = ventaRepository.findBySerieSucursalId(usuarioActualService.obtenerSucursalId());
        Map<UUID, Map<UUID, SaldoDetalleVenta>> saldosBatch = saldoVentaService.consultarSaldos(
                ventas.stream().map(Venta::getId).toList());
        return ventas.stream()
                .map(v -> mapearLogisticaResponse(v, saldosBatch.get(v.getId())))
                .filter(v -> v.estado() == EstadoDespacho.PENDIENTE_DESPACHO
                        || v.estado() == EstadoDespacho.DESPACHO_PARCIAL)
                .toList();
    }

    @Transactional(readOnly = true)
    public VentaLogisticaResponse obtenerPendientesDespacho(UUID ventaId) {
        Venta venta = ventaRepository.findByIdAndSerieSucursalId(ventaId, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Venta no encontrada con ID: " + ventaId));
        return mapearLogisticaResponse(venta, null);
    }

    @Transactional(readOnly = true)
    public VentaLogisticaResponse obtenerCantidadesDevolvibles(UUID ventaId) {
        Venta venta = ventaRepository.findByIdAndSerieSucursalId(ventaId, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Venta no encontrada con ID: " + ventaId));
        return mapearLogisticaResponse(venta, null);
    }

    private VentaLogisticaResponse mapearLogisticaResponse(Venta v, Map<UUID, SaldoDetalleVenta> saldosPre) {
        Map<UUID, SaldoDetalleVenta> saldos = saldosPre != null ? saldosPre : saldoVentaService.consultarSaldos(v.getId());
        EstadoDespacho estado = saldoVentaService.calcularEstado(saldos.values());
        List<DetalleVentaLogisticaResponse> detalles = detalleVentaRepository.findByVentaId(v.getId()).stream()
                .map(d -> {
                    SaldoDetalleVenta s = saldos.get(d.getId());
                    return new DetalleVentaLogisticaResponse(
                            d.getId(),
                            d.getProducto().getId(),
                            d.getProducto().getCodigoProducto(),
                            d.getProducto().getNombre(),
                            d.getProducto().getUnidadMedida().getCodigo(),
                            s.vendido(),
                            s.despachado(),
                            s.cancelado(),
                            s.pendiente(),
                            s.devuelto(),
                            s.devolvible()
                    );
                })
                .toList();

        return new VentaLogisticaResponse(
                v.getId(),
                formatearNumero(v.getSerie(), v.getCorrelativo()),
                v.getCliente().getId(),
                v.getCliente().getRuc(),
                v.getCliente().getRazonSocial(),
                v.getCliente().getDireccion(),
                v.getCliente().getUbigeo(),
                v.getFechaVenta(),
                estado,
                detalles
        );
    }

    private VentaResponse mapearVentaResponse(Venta v, Map<UUID, SaldoDetalleVenta> saldosPre) {
        Map<UUID, SaldoDetalleVenta> saldos = saldosPre != null ? saldosPre : saldoVentaService.consultarSaldos(v.getId());
        EstadoDespacho estado = saldoVentaService.calcularEstado(saldos.values());
        BigDecimal importeVigente = saldoVentaService.calcularImporteVigente(v.getId(), v.getImporteTotal());

        List<DetalleVentaResponse> detalles = detalleVentaRepository.findByVentaId(v.getId()).stream()
                .map(d -> mapearDetalleResponse(d, saldos.get(d.getId())))
                .toList();

        List<Comprobante> comprobantes = comprobanteRepository.findAllRelacionadosAVenta(v.getId());
        DocumentoResumenResponse factura = null;
        List<DocumentoResumenResponse> notasCredito = new ArrayList<>();
        List<DocumentoResumenResponse> notasDebito = new ArrayList<>();

        for (Comprobante c : comprobantes) {
            String tipo = c.getSerie().getTipoDocumento();
            DocumentoResumenResponse resumen = new DocumentoResumenResponse(
                    c.getId(),
                    formatearNumero(c.getSerie(), c.getCorrelativo()),
                    tipo,
                    c.getFechaEmision(),
                    c.getImporteTotal(),
                    "EMITIDO"
            );
            if ("FACTURA".equalsIgnoreCase(tipo)) {
                factura = resumen;
            } else if ("NOTA_CREDITO".equalsIgnoreCase(tipo)) {
                notasCredito.add(resumen);
            } else if ("NOTA_DEBITO".equalsIgnoreCase(tipo)) {
                notasDebito.add(resumen);
            }
        }

        List<DocumentoResumenResponse> guias = guiaRemisionRepository
                .findByVentaIdOrderByFechaEmisionDesc(v.getId()).stream()
                .map((GuiaRemision g) -> new DocumentoResumenResponse(
                        g.getId(),
                        formatearNumero(g.getSerie(), g.getCorrelativo()),
                        g.getSerie().getTipoDocumento(),
                        g.getFechaEmision(),
                        null,
                        "EMITIDA"
                ))
                .toList();

        List<DocumentoResumenResponse> devoluciones = devolucionRepository
                .findByVentaIdOrderByFechaRegistroDesc(v.getId()).stream()
                .map((Devolucion d) -> new DocumentoResumenResponse(
                        d.getId(),
                        formatearNumero(d.getSerie(), d.getCorrelativo()),
                        d.getSerie().getTipoDocumento(),
                        d.getFechaRegistro(),
                        null,
                        "REGISTRADA"
                ))
                .toList();

        return new VentaResponse(
                v.getId(),
                v.getSerie().getId(),
                v.getSerie().getSerie(),
                v.getCorrelativo(),
                formatearNumero(v.getSerie(), v.getCorrelativo()),
                v.getCliente().getId(),
                v.getCliente().getRazonSocial(),
                v.getProforma() != null ? v.getProforma().getId() : null,
                v.getUsuario().getId(),
                v.getUsuario().getNombre() + " " + v.getUsuario().getApellido(),
                v.getFechaVenta(),
                v.getMoneda(),
                v.getFormaPago(),
                estado,
                v.getSubtotal(),
                v.getDescuento(),
                v.getIgv(),
                v.getOtrosCargos(),
                v.getImporteTotal(),
                importeVigente,
                detalles,
                factura,
                guias,
                notasCredito,
                notasDebito,
                devoluciones
        );
    }

    private DetalleVentaResponse mapearDetalleResponse(DetalleVenta d, SaldoDetalleVenta s) {
        return new DetalleVentaResponse(
                d.getId(),
                d.getProducto().getId(),
                d.getProducto().getCodigoProducto(),
                d.getProducto().getNombre(),
                d.getProducto().getUnidadMedida().getCodigo(),
                d.getCantidad(),
                s != null ? s.despachado() : BigDecimal.ZERO,
                s != null ? s.cancelado() : BigDecimal.ZERO,
                s != null ? s.pendiente() : d.getCantidad(),
                s != null ? s.devuelto() : BigDecimal.ZERO,
                s != null ? s.devolvible() : BigDecimal.ZERO,
                s != null ? s.entregaNeta() : BigDecimal.ZERO,
                d.getPrecioUnitario(),
                d.getDescuento(),
                d.getTipoAfeccion(),
                d.getIgv(),
                d.getTotal()
        );
    }

    private String formatearNumero(Serie serie, Long correlativo) {
        return serie.getSerie() + "-" + String.format("%06d", correlativo);
    }
}
