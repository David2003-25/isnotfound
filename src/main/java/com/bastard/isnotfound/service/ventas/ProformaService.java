package com.bastard.isnotfound.service.ventas;

import com.bastard.isnotfound.dto.ventas.request.CrearProformaRequest;
import com.bastard.isnotfound.dto.ventas.request.ItemProformaRequest;
import com.bastard.isnotfound.dto.ventas.response.DetalleProformaResponse;
import com.bastard.isnotfound.dto.ventas.response.ProformaResponse;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.enums.EstadoProforma;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.model.ventas.Cliente;
import com.bastard.isnotfound.model.ventas.DetalleProforma;
import com.bastard.isnotfound.model.ventas.Proforma;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.ventas.ClienteRepository;
import com.bastard.isnotfound.repository.ventas.DetalleProformaRepository;
import com.bastard.isnotfound.repository.ventas.ProformaRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.comun.CalculoImportesService;
import com.bastard.isnotfound.service.comun.DocumentoPdfService;
import com.bastard.isnotfound.service.empresa.EmpresaService;
import com.bastard.isnotfound.service.empresa.SerieService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProformaService {

    private final ProformaRepository proformaRepository;
    private final DetalleProformaRepository detalleProformaRepository;
    private final ClienteRepository clienteRepository;
    private final ProductoRepository productoRepository;
    private final SerieService serieService;
    private final UsuarioActualService usuarioActualService;
    private final CalculoImportesService calculoImportesService;
    private final AuditoriaService auditoriaService;
    private final FechaPeruService fechaPeruService;
    private final EmpresaService empresaService;
    private final DocumentoPdfService documentoPdfService;

    @Transactional(readOnly = true)
    public byte[] generarPdf(UUID id) {
        Proforma proforma = obtenerProformaAutorizada(id);
        ProformaResponse respuesta = convertirProformaAResponse(proforma, detalleProformaRepository.findByProformaId(id));
        var empresa = empresaService.obtenerConfiguracionPrincipal();
        return documentoPdfService.generarPdfProforma(respuesta,
                new DocumentoPdfService.Emisor(empresa.ruc(), empresa.razonSocial(), empresa.direccionFiscal(),
                        DocumentoPdfService.ubicacionFiscal(empresa.distrito(), empresa.provincia(), empresa.departamento())),
                proforma.getCliente().getRuc(), proforma.getCliente().getDireccion());
    }

    @Transactional
    public ProformaResponse crearProforma(CrearProformaRequest request) {
        if (request.items() == null || request.items().isEmpty()) {
            throw new ReglaNegocioException("La proforma debe contener al menos un producto");
        }

        Usuario usuario = usuarioActualService.obtenerUsuario();
        LocalDate hoyLima = fechaPeruService.hoy();

        if (request.fechaVencimiento() != null && request.fechaVencimiento().isBefore(hoyLima)) {
            throw new ReglaNegocioException("La fecha de vencimiento no puede ser anterior a hoy");
        }

        Cliente cliente = clienteRepository.findByIdParaDocumento(request.clienteId())
                .orElseThrow(
                        () -> new RecursoNoEncontradoException("Cliente no encontrado con ID: " + request.clienteId()));
        if (!Boolean.TRUE.equals(cliente.getEstado())) {
            throw new ReglaNegocioException("El cliente seleccionado está inactivo");
        }

        Serie serie = serieService.resolverSerie("PROFORMA", usuario.getSucursal().getId());
        Long correlativo = serieService.generarSiguienteCorrelativo(serie.getId(), "PROFORMA",
                usuario.getSucursal().getId());

        Proforma proforma = new Proforma();
        proforma.setCliente(cliente);
        proforma.setUsuario(usuario);
        proforma.setSerie(serie);
        proforma.setCorrelativo(correlativo);
        proforma.setFechaProforma(hoyLima);
        proforma.setFechaVencimiento(request.fechaVencimiento());
        proforma.setMoneda(request.moneda());
        proforma.setObservaciones(request.observaciones());
        proforma.setEstado(EstadoProforma.VIGENTE);

        Proforma guardada = proformaRepository.save(proforma);
        List<DetalleProforma> detallesGuardados = new ArrayList<>();
        List<CalculoImportesService.ImporteLinea> lineasCalculadas = new ArrayList<>();

        for (ItemProformaRequest item : request.items()) {
            Producto producto = productoRepository.findById(item.productoId())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Producto no encontrado con ID: " + item.productoId()));
            if (!Boolean.TRUE.equals(producto.getEstado())) {
                throw new ReglaNegocioException("El producto " + producto.getNombre() + " está inactivo");
            }

            String tipoAfeccion = producto
                    .getTipoAfectacionIgv()
                    .getCodigoSunat();

            BigDecimal tasa = calculoImportesService
                    .tasaPorAfeccion(tipoAfeccion);
            var imp = calculoImportesService.calcularLinea(item.cantidad(), item.precioUnitario(), item.descuento(),
                    tasa);
            lineasCalculadas.add(imp);

            DetalleProforma detalle = new DetalleProforma();
            detalle.setProforma(guardada);
            detalle.setProducto(producto);
            detalle.setCodigoProducto(producto.getCodigoProducto());
            detalle.setCantidad(item.cantidad());
            detalle.setPrecioUnitario(item.precioUnitario());
            detalle.setDescuento(imp.base().descuento());
            detalle.setTipoAfeccion(tipoAfeccion);
            detalle.setIgv(imp.igv());
            detalle.setTotal(imp.total());
            detallesGuardados.add(detalleProformaRepository.save(detalle));
        }

        var doc = calculoImportesService.sumarDocumento(lineasCalculadas);
        guardada.setSubtotal(doc.subtotal());
        guardada.setDescuento(doc.descuento());
        guardada.setIgv(doc.igv());
        guardada.setImporteTotal(doc.total());
        guardada = proformaRepository.save(guardada);

        auditoriaService.registrarEvento("VENTAS", "CREAR", "Proforma", guardada.getId().toString(),
                "Proforma creada: " + serie.getSerie() + "-" + String.format("%06d", correlativo));

        return convertirProformaAResponse(guardada, detallesGuardados);
    }

    @Transactional
    public void cancelarProforma(UUID proformaId) {
        Proforma proforma = proformaRepository.findByIdForUpdate(proformaId)
                .filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("Proforma no encontrada con ID: " + proformaId));

        String efectivo = estadoEfectivo(proforma, fechaPeruService.hoy());
        if (!"VIGENTE".equals(efectivo)) {
            throw new ReglaNegocioException(
                    "Solo se puede cancelar una proforma en estado VIGENTE (estado actual: " + efectivo + ")");
        }
        proforma.setEstado(EstadoProforma.CANCELADA);
        proformaRepository.save(proforma);

        auditoriaService.registrarEvento("VENTAS", "CANCELAR", "Proforma", proformaId.toString(),
                "Proforma cancelada");
    }

    public String estadoEfectivo(Proforma p, LocalDate hoyLima) {
        if (p.getEstado() == EstadoProforma.VIGENTE &&
                p.getFechaVencimiento() != null &&
                hoyLima.isAfter(p.getFechaVencimiento())) {
            return "VENCIDA";
        }
        return p.getEstado().name();
    }

    @Transactional(readOnly = true)
    public List<ProformaResponse> listarTodas() {
        return convertirListProformasAResponse(
                proformaRepository.findBySerieSucursalId(usuarioActualService.obtenerSucursalId()));
    }

    @Transactional(readOnly = true)
    public ProformaResponse obtenerPorId(UUID id) {
        Proforma p = obtenerProformaAutorizada(id);
        return convertirProformaAResponse(p, detalleProformaRepository.findByProformaId(id));
    }

    private Proforma obtenerProformaAutorizada(UUID id) {
        return proformaRepository.findByIdAndSerieSucursalId(id, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Proforma no encontrada con ID: " + id));
    }

    @Transactional(readOnly = true)
    public List<ProformaResponse> listarPorCliente(UUID clienteId) {
        return convertirListProformasAResponse(proformaRepository.findByClienteId(clienteId).stream()
                .filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId())).toList());
    }

    @Transactional(readOnly = true)
    public List<ProformaResponse> listarPorEstado(String estado) {
        String norm = estado.trim().toUpperCase();
        LocalDate hoy = fechaPeruService.hoy();
        return proformaRepository.findBySerieSucursalId(usuarioActualService.obtenerSucursalId()).stream()
                .filter(p -> estadoEfectivo(p, hoy).equals(norm))
                .map(p -> convertirProformaAResponse(p, detalleProformaRepository.findByProformaId(p.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DetalleProformaResponse> listarDetalles(UUID proformaId) {
        proformaRepository.findByIdAndSerieSucursalId(proformaId, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Documento no encontrado"));
        return convertirListDetallesAResponse(detalleProformaRepository.findByProformaId(proformaId));
    }

    public ProformaResponse convertirProformaAResponse(Proforma p, List<DetalleProforma> detalles) {
        String numCompleto = p.getSerie().getSerie() + "-" + String.format("%06d", p.getCorrelativo());
        String est = estadoEfectivo(p, fechaPeruService.hoy());
        return new ProformaResponse(
                p.getId(),
                p.getCliente().getId(),
                p.getCliente().getRazonSocial(),
                p.getUsuario().getId(),
                p.getUsuario().getNombre() + " " + p.getUsuario().getApellido(),
                p.getSerie().getId(),
                p.getSerie().getSerie(),
                p.getCorrelativo(),
                numCompleto,
                p.getMoneda(),
                p.getFechaProforma(),
                p.getFechaVencimiento(),
                est,
                p.getObservaciones(),
                p.getSubtotal(),
                p.getDescuento(),
                p.getIgv(),
                p.getImporteTotal(),
                convertirListDetallesAResponse(detalles));
    }

    public List<ProformaResponse> convertirListProformasAResponse(List<Proforma> proformas) {
        return proformas.stream()
                .map(p -> convertirProformaAResponse(p, detalleProformaRepository.findByProformaId(p.getId())))
                .toList();
    }

    public DetalleProformaResponse convertirDetalleProformaAResponse(DetalleProforma d) {
        return new DetalleProformaResponse(
                d.getId(),
                d.getProducto().getId(),
                d.getCodigoProducto() != null ? d.getCodigoProducto() : d.getProducto().getCodigoProducto(),
                d.getProducto().getNombre(),
                d.getProducto().getUnidadMedida().getNombre(),
                d.getCantidad(),
                d.getPrecioUnitario(),
                d.getDescuento(),
                d.getTipoAfeccion(),
                d.getIgv(),
                d.getTotal());
    }

    public List<DetalleProformaResponse> convertirListDetallesAResponse(List<DetalleProforma> detalles) {
        return detalles.stream().map(this::convertirDetalleProformaAResponse).toList();
    }
}
