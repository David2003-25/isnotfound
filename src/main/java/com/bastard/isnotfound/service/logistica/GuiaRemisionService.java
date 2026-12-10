package com.bastard.isnotfound.service.logistica;

import com.bastard.isnotfound.dto.logistica.request.RegistrarGreVentaRequest;
import com.bastard.isnotfound.dto.logistica.response.GuiaRemisionResponse;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.empresa.Empresa;
import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.enums.TipoDocumento;
import com.bastard.isnotfound.model.inventario.Almacen;
import com.bastard.isnotfound.model.logistica.DetalleGuiaRemision;
import com.bastard.isnotfound.model.logistica.DetalleTraslado;
import com.bastard.isnotfound.model.logistica.GuiaRemision;
import com.bastard.isnotfound.model.logistica.Traslado;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.model.ventas.DetalleVenta;
import com.bastard.isnotfound.model.ventas.Venta;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.inventario.ProductoAlmacenRepository;
import com.bastard.isnotfound.repository.logistica.DetalleGuiaRemisionRepository;
import com.bastard.isnotfound.repository.logistica.GuiaRemisionRepository;
import com.bastard.isnotfound.repository.ventas.DetalleVentaRepository;
import com.bastard.isnotfound.repository.ventas.VentaRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;
import com.bastard.isnotfound.service.comun.CalculoImportesService;
import com.bastard.isnotfound.service.comun.DocumentoPdfService;
import com.bastard.isnotfound.service.empresa.SerieService;
import com.bastard.isnotfound.service.inventario.InventarioService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import com.bastard.isnotfound.service.ventas.SaldoVentaService;
import com.bastard.isnotfound.service.ventas.SaldoVentaService.SaldoDetalleVenta;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
public class GuiaRemisionService {

    private final GuiaRemisionRepository guiaRemisionRepository;
    private final DetalleGuiaRemisionRepository detalleGuiaRemisionRepository;
    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final AlmacenRepository almacenRepository;
    private final SucursalRepository sucursalRepository;
    private final ProductoRepository productoRepository;
    private final ProductoAlmacenRepository productoAlmacenRepository;
    private final SerieService serieService;
    private final EmpresaRepository empresaRepository;
    private final InventarioService inventarioService;
    private final UsuarioActualService usuarioActualService;
    private final SaldoVentaService saldoVentaService;
    private final TransporteValidator transporteValidator;
    private final CalculoImportesService calculoImportesService;
    private final AuditoriaService auditoriaService;
    private final FechaPeruService fechaPeruService;
    private final DocumentoPdfService documentoPdfService;

    @Transactional
    public GuiaRemisionResponse registrarGreVenta(RegistrarGreVentaRequest request) {
        String modalidad = transporteValidator.validarYNormalizar(
                request.modalidadTransporte(),
                request.transportistaRuc(),
                request.transportistaRazonSocial(),
                request.placaVehiculo(),
                request.conductorDni(),
                request.conductorNombre(),
                request.conductorLicencia()
        );

        Set<UUID> detalleIdsUnicos = new HashSet<>();
        for (var detReq : request.detalles()) {
            calculoImportesService.validarEscala(detReq.cantidad(), 3, "cantidad");
            if (!detalleIdsUnicos.add(detReq.detalleVentaId())) {
                throw new ReglaNegocioException("No se permite repetir detalleVentaId en la misma GRE: " + detReq.detalleVentaId());
            }
        }

        // Orden 1: Venta
        Venta venta = ventaRepository.findByIdForUpdate(request.ventaId()).filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("Venta no encontrada"));

        Map<UUID, SaldoDetalleVenta> saldos = saldoVentaService.consultarSaldos(venta.getId());
        Map<UUID, DetalleVenta> detallesVentaMap = new LinkedHashMap<>();
        Map<UUID, BigDecimal> cantidadesPorProducto = new TreeMap<>();

        for (var detReq : request.detalles()) {
            DetalleVenta dv = detalleVentaRepository.findById(detReq.detalleVentaId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Detalle de venta no encontrado"));
            if (!dv.getVenta().getId().equals(venta.getId())) {
                throw new ReglaNegocioException("El detalle no pertenece a la venta indicada");
            }
            SaldoDetalleVenta saldo = saldos.get(dv.getId());
            if (saldo == null || saldo.pendiente().compareTo(detReq.cantidad()) < 0) {
                throw new ReglaNegocioException(
                        "La cantidad a despachar excede el saldo pendiente de " + dv.getProducto().getNombre());
            }
            detallesVentaMap.put(dv.getId(), dv);
            cantidadesPorProducto.merge(dv.getProducto().getId(), detReq.cantidad(), BigDecimal::add);
        }

        // Orden 2: Productos ordenados por UUID
        Map<UUID, Producto> productosBloqueados = new HashMap<>();
        for (var entry : cantidadesPorProducto.entrySet()) {
            Producto producto = productoRepository.findByIdForUpdate(entry.getKey())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado"));
            BigDecimal reserva = inventarioService.reservaLocal(producto);
            if (reserva.compareTo(entry.getValue()) < 0) {
                throw new ReglaNegocioException("Reserva de la sucursal insuficiente para despachar: " + producto.getNombre());
            }
            productosBloqueados.put(producto.getId(), producto);
        }

        // Orden 3: Sucursal y Almacén origen
        UUID sucursalId = almacenRepository.findSucursalIdByAlmacenId(request.almacenOrigenId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Almacén origen no encontrado"));
        usuarioActualService.validarSucursal(sucursalId);
        Sucursal sucursal = sucursalRepository.findByIdForUpdate(sucursalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada"));
        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException("La sucursal del almacén origen está inactiva");
        }
        Almacen almacenOrigen = almacenRepository.findByIdForUpdate(request.almacenOrigenId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Almacén origen no encontrado"));
        if (!Boolean.TRUE.equals(almacenOrigen.getEstado())) {
            throw new ReglaNegocioException("El almacén origen no está activo");
        }

        // Validar utilizable local por producto antes de mutar
        for (var entry : cantidadesPorProducto.entrySet()) {
            var pa = productoAlmacenRepository.findByAlmacenIdAndProductoIdForUpdate(almacenOrigen.getId(), entry.getKey())
                    .orElseThrow(() -> new ReglaNegocioException("Sin stock en el almacén origen para: "
                            + productosBloqueados.get(entry.getKey()).getNombre()));
            BigDecimal utilizable = pa.getStockFisico().subtract(pa.getStockRevision());
            if (utilizable.compareTo(entry.getValue()) < 0) {
                throw new ReglaNegocioException("Stock utilizable local insuficiente en almacén para: "
                        + productosBloqueados.get(entry.getKey()).getNombre());
            }
        }

        // Orden 4: Serie
        Serie serie = serieService.resolverSerie(
                TipoDocumento.GRE.name(), sucursal.getId());
        Long correlativo = serieService.generarSiguienteCorrelativo(
                serie.getId(), TipoDocumento.GRE.name(), sucursal.getId());

        Empresa empresa = empresaRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("No existe configuración de empresa"));
        Usuario usuario = usuarioActualService.obtenerUsuario();

        GuiaRemision gre = new GuiaRemision();
        gre.setSerie(serie);
        gre.setCorrelativo(correlativo);
        gre.setVenta(venta);
        gre.setAlmacenOrigen(almacenOrigen);
        gre.setUsuario(usuario);
        gre.setMotivoTraslado("VENTA");
        gre.setFechaEmision(fechaPeruService.ahora());
        gre.setFechaInicioTraslado(fechaPeruService.hoy());
        gre.setObservaciones(request.observaciones());
        gre.setModalidadTransporte(modalidad);
        gre.setTransportistaRuc(request.transportistaRuc());
        gre.setTransportistaRazonSocial(request.transportistaRazonSocial());
        gre.setPlacaVehiculo(request.placaVehiculo());
        gre.setConductorDni(request.conductorDni());
        gre.setConductorNombre(request.conductorNombre());
        gre.setConductorLicencia(request.conductorLicencia());
        gre.setUbigeoPartida(almacenOrigen.getUbigeo());
        gre.setDireccionPartida(almacenOrigen.getUbicacion() != null
                ? almacenOrigen.getUbicacion()
                : "Almacén " + almacenOrigen.getCodigo());
        gre.setUbigeoLlegada(request.ubigeoLlegada());
        gre.setDireccionLlegada(request.direccionLlegada());
        gre.setDestinatarioRuc(venta.getCliente().getRuc());
        gre.setDestinatarioRazonSocial(venta.getCliente().getRazonSocial());
        gre.setEmisorRuc(empresa.getRuc());
        gre.setEmisorRazonSocial(empresa.getRazonSocial());
        gre.setEmisorDireccion(empresa.getDireccionFiscal());

        GuiaRemision guardada = guiaRemisionRepository.save(gre);
        List<DetalleGuiaRemision> detallesGuardados = new ArrayList<>();
        String numeroGre = serie.getSerie() + "-" + String.format("%06d", correlativo);

        for (var detReq : request.detalles()) {
            DetalleVenta dv = detallesVentaMap.get(detReq.detalleVentaId());
            Producto producto = productosBloqueados.get(dv.getProducto().getId());

            inventarioService.despacharVenta(
                    almacenOrigen.getId(),
                    producto,
                    detReq.cantidad(),
                    guardada.getId(),
                    usuario,
                    "Despacho GRE " + numeroGre
            );

            DetalleGuiaRemision dgre = new DetalleGuiaRemision();
            dgre.setGuiaRemision(guardada);
            dgre.setDetalleVenta(dv);
            dgre.setCantidad(detReq.cantidad());
            dgre.setCodigoProducto(producto.getCodigoProducto());
            dgre.setNombreProducto(producto.getNombre());
            dgre.setUnidadMedida(producto.getUnidadMedida().getNombre());
            detallesGuardados.add(detalleGuiaRemisionRepository.save(dgre));
        }

        auditoriaService.registrarEvento(
                "ALMACENES", "EMITIR_GRE", "GUIA_REMISION", guardada.getId().toString(),
                "GRE de venta " + numeroGre + " emitida para venta " + venta.getId());

        return mapToResponse(guardada, detallesGuardados);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public GuiaRemisionResponse generarGreTraslado(
            Traslado traslado,
            Serie serieGre,
            Almacen origen,
            Almacen destino,
            Empresa empresa,
            Usuario usuario,
            String modalidadTransporte,
            String transportistaRuc,
            String transportistaRazonSocial,
            String placaVehiculo,
            String conductorDni,
            String conductorNombre,
            String conductorLicencia,
            String observaciones,
            List<DetalleTraslado> detallesTraslado) {

        if (guiaRemisionRepository.findByTrasladoId(traslado.getId()).isPresent()) {
            throw new ReglaNegocioException("El traslado ya cuenta con una GRE emitida");
        }

        String modalidad = transporteValidator.validarYNormalizar(
                modalidadTransporte,
                transportistaRuc,
                transportistaRazonSocial,
                placaVehiculo,
                conductorDni,
                conductorNombre,
                conductorLicencia
        );

        Long corrGre = serieService.generarSiguienteCorrelativo(
                serieGre.getId(), TipoDocumento.GRE.name(), origen.getSucursal().getId());

        GuiaRemision gre = new GuiaRemision();
        gre.setSerie(serieGre);
        gre.setCorrelativo(corrGre);
        gre.setTraslado(traslado);
        gre.setAlmacenOrigen(origen);
        gre.setUsuario(usuario);
        gre.setMotivoTraslado("TRASLADO_INTERNO");
        gre.setFechaEmision(fechaPeruService.ahora());
        gre.setFechaInicioTraslado(fechaPeruService.hoy());
        gre.setObservaciones(observaciones);
        gre.setModalidadTransporte(modalidad);
        gre.setTransportistaRuc(transportistaRuc);
        gre.setTransportistaRazonSocial(transportistaRazonSocial);
        gre.setPlacaVehiculo(placaVehiculo);
        gre.setConductorDni(conductorDni);
        gre.setConductorNombre(conductorNombre);
        gre.setConductorLicencia(conductorLicencia);
        gre.setUbigeoPartida(origen.getUbigeo());
        gre.setDireccionPartida(origen.getUbicacion() != null
                ? origen.getUbicacion()
                : "Almacén " + origen.getCodigo());
        gre.setUbigeoLlegada(destino.getUbigeo());
        gre.setDireccionLlegada(destino.getUbicacion() != null
                ? destino.getUbicacion()
                : "Almacén " + destino.getCodigo());
        gre.setDestinatarioRuc(empresa.getRuc());
        gre.setDestinatarioRazonSocial(empresa.getRazonSocial());
        gre.setEmisorRuc(empresa.getRuc());
        gre.setEmisorRazonSocial(empresa.getRazonSocial());
        gre.setEmisorDireccion(empresa.getDireccionFiscal());
        GuiaRemision greGuardada = guiaRemisionRepository.save(gre);

        List<DetalleGuiaRemision> detallesGre = new ArrayList<>();
        for (DetalleTraslado dt : detallesTraslado) {
            DetalleGuiaRemision dgre = new DetalleGuiaRemision();
            dgre.setGuiaRemision(greGuardada);
            dgre.setDetalleTraslado(dt);
            dgre.setCantidad(dt.getCantidad());
            dgre.setCodigoProducto(dt.getProducto().getCodigoProducto());
            dgre.setNombreProducto(dt.getProducto().getNombre());
            dgre.setUnidadMedida(dt.getProducto().getUnidadMedida().getNombre());
            detallesGre.add(detalleGuiaRemisionRepository.save(dgre));
        }

        return mapToResponse(greGuardada, detallesGre);
    }

    @Transactional(readOnly = true)
    public List<GuiaRemisionResponse> listarTodas() {
        boolean puedeVerInternas = tieneAutoridadAlmacenes();
        List<GuiaRemision> lista = puedeVerInternas
                ? guiaRemisionRepository.findBySerieSucursalId(usuarioActualService.obtenerSucursalId())
                : guiaRemisionRepository.findByVentaIsNotNullOrderByFechaEmisionDesc().stream().filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId())).toList();
        return lista.stream()
                .map(g -> mapToResponse(g, detalleGuiaRemisionRepository.findByGuiaRemisionId(g.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public GuiaRemisionResponse obtenerPorId(UUID id) {
        GuiaRemision guia = obtenerGuiaAutorizada(id);
        return mapToResponse(guia, detalleGuiaRemisionRepository.findByGuiaRemisionId(id));
    }

    private GuiaRemision obtenerGuiaAutorizada(UUID id) {
        GuiaRemision g = guiaRemisionRepository.findByIdAndSerieSucursalId(id, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("GRE no encontrada"));
        if (g.getVenta() == null && !tieneAutoridadAlmacenes()) {
            throw new AccessDeniedException("No tiene autorización para consultar GRE de traslado interno");
        }
        return g;
    }

    @Transactional(readOnly = true)
    public List<GuiaRemisionResponse> listarPorVenta(UUID ventaId) {
        return guiaRemisionRepository.findByVentaIdOrderByFechaEmisionDesc(ventaId).stream().filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId())).toList().stream()
                .map(g -> mapToResponse(g, detalleGuiaRemisionRepository.findByGuiaRemisionId(g.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] generarPdfSimulado(UUID id) {
        GuiaRemision g = obtenerGuiaAutorizada(id);
        GuiaRemisionResponse respuesta = mapToResponse(g, detalleGuiaRemisionRepository.findByGuiaRemisionId(id));
        String referencia = null;
        if (g.getVenta() != null) {
            Venta venta = g.getVenta();
            referencia = "Venta " + venta.getSerie().getSerie() + "-" + String.format("%06d", venta.getCorrelativo());
        } else if (g.getTraslado() != null) {
            Traslado traslado = g.getTraslado();
            referencia = "Traslado " + traslado.getSerie().getSerie() + "-" + String.format("%06d", traslado.getCorrelativo());
        }
        return documentoPdfService.generarPdfGuiaRemision(respuesta,
                new DocumentoPdfService.Emisor(g.getEmisorRuc(), g.getEmisorRazonSocial(), g.getEmisorDireccion()),
                new DocumentoPdfService.Transporte(g.getPlacaVehiculo(), g.getConductorDni(),
                        g.getConductorNombre(), g.getConductorLicencia(), g.getTransportistaRuc(),
                        g.getTransportistaRazonSocial()), referencia);
    }

    private boolean tieneAutoridadAlmacenes() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        return auth.getAuthorities().stream()
                .anyMatch(a -> "ALMACENES".equals(a.getAuthority()));
    }

    public GuiaRemisionResponse mapToResponse(GuiaRemision g, List<DetalleGuiaRemision> detalles) {
        String numCompleto = g.getSerie().getSerie() + "-" + String.format("%06d", g.getCorrelativo());
        List<GuiaRemisionResponse.DetalleGreResponse> dets = detalles.stream()
                .map(d -> new GuiaRemisionResponse.DetalleGreResponse(
                        d.getId(),
                        d.getDetalleVenta() != null ? d.getDetalleVenta().getId() : null,
                        d.getDetalleTraslado() != null ? d.getDetalleTraslado().getId() : null,
                        d.getCodigoProducto(),
                        d.getNombreProducto(),
                        d.getUnidadMedida(),
                        d.getCantidad()
                )).toList();

        return new GuiaRemisionResponse(
                g.getId(),
                numCompleto,
                g.getSerie().getId(),
                g.getCorrelativo(),
                g.getVenta() != null ? g.getVenta().getId() : null,
                g.getTraslado() != null ? g.getTraslado().getId() : null,
                g.getAlmacenOrigen() != null ? g.getAlmacenOrigen().getId() : null,
                g.getMotivoTraslado(),
                g.getFechaEmision(),
                g.getFechaInicioTraslado(),
                g.getModalidadTransporte(),
                g.getDireccionPartida(),
                g.getDireccionLlegada(),
                g.getDestinatarioRuc(),
                g.getDestinatarioRazonSocial(),
                g.getObservaciones(),
                dets
        );
    }
}
