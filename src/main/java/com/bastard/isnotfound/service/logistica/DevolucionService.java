package com.bastard.isnotfound.service.logistica;

import com.bastard.isnotfound.dto.logistica.request.EvaluarDevolucionRequest;
import com.bastard.isnotfound.dto.logistica.request.RegistrarDevolucionRequest;
import com.bastard.isnotfound.dto.logistica.response.DevolucionResponse;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.enums.TipoDocumento;
import com.bastard.isnotfound.model.inventario.Almacen;
import com.bastard.isnotfound.model.logistica.DetalleDevolucion;
import com.bastard.isnotfound.model.logistica.Devolucion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.model.ventas.DetalleVenta;
import com.bastard.isnotfound.model.ventas.Venta;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.inventario.ProductoAlmacenRepository;
import com.bastard.isnotfound.repository.logistica.DetalleDevolucionRepository;
import com.bastard.isnotfound.repository.logistica.DevolucionRepository;
import com.bastard.isnotfound.repository.ventas.DetalleVentaRepository;
import com.bastard.isnotfound.repository.ventas.VentaRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;
import com.bastard.isnotfound.service.comun.CalculoImportesService;
import com.bastard.isnotfound.service.empresa.SerieService;
import com.bastard.isnotfound.service.inventario.InventarioService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import com.bastard.isnotfound.service.ventas.SaldoVentaService;
import com.bastard.isnotfound.service.ventas.SaldoVentaService.SaldoDetalleVenta;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DevolucionService {

    private final DevolucionRepository devolucionRepository;
    private final DetalleDevolucionRepository detalleDevolucionRepository;
    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final AlmacenRepository almacenRepository;
    private final ProductoAlmacenRepository productoAlmacenRepository;
    private final SucursalRepository sucursalRepository;
    private final ProductoRepository productoRepository;
    private final SerieService serieService;
    private final InventarioService inventarioService;
    private final UsuarioActualService usuarioActualService;
    private final SaldoVentaService saldoVentaService;
    private final CalculoImportesService calculoImportesService;
    private final AuditoriaService auditoriaService;
    private final FechaPeruService fechaPeruService;

    @Transactional
    public DevolucionResponse registrarDevolucion(RegistrarDevolucionRequest request) {
        Set<UUID> detalleIdsUnicos = new HashSet<>();
        for (var detReq : request.detalles()) {
            calculoImportesService.validarEscala(detReq.cantidad(), 3, "cantidad");
            if (!detalleIdsUnicos.add(detReq.detalleVentaId())) {
                throw new ReglaNegocioException("No se permite repetir detalleVentaId en la devolución: " + detReq.detalleVentaId());
            }
        }

        // Orden 1: Venta
        Venta venta = ventaRepository.findByIdForUpdate(request.ventaId()).filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("Venta no encontrada"));

        Map<UUID, SaldoDetalleVenta> saldos = saldoVentaService.consultarSaldos(venta.getId());
        Map<UUID, DetalleVenta> detallesVentaMap = new LinkedHashMap<>();
        Set<UUID> productoIdsOrdenados = new TreeSet<>();

        for (var detReq : request.detalles()) {
            DetalleVenta dv = detalleVentaRepository.findById(detReq.detalleVentaId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Detalle de venta no encontrado"));
            if (!dv.getVenta().getId().equals(venta.getId())) {
                throw new ReglaNegocioException("El detalle no pertenece a la venta indicada");
            }
            SaldoDetalleVenta saldo = saldos.get(dv.getId());
            if (saldo == null || saldo.devolvible().compareTo(detReq.cantidad()) < 0) {
                throw new ReglaNegocioException(
                        "La cantidad a devolver excede lo despachado disponible para " + dv.getProducto().getNombre());
            }
            detallesVentaMap.put(dv.getId(), dv);
            productoIdsOrdenados.add(dv.getProducto().getId());
        }

        // Orden 2: Productos ordenados por UUID
        Map<UUID, Producto> productosBloqueados = new HashMap<>();
        for (UUID prodId : productoIdsOrdenados) {
            productosBloqueados.put(prodId, productoRepository.findByIdForUpdate(prodId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado")));
        }

        // Orden 3: Sucursal y Almacén receptor
        UUID sucursalId = almacenRepository.findSucursalIdByAlmacenId(request.almacenId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Almacén receptor no encontrado"));
        usuarioActualService.validarSucursal(sucursalId);
        Sucursal sucursal = sucursalRepository.findByIdForUpdate(sucursalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada"));
        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException("La sucursal del almacén receptor está inactiva");
        }
        Almacen almacen = almacenRepository.findByIdForUpdate(request.almacenId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Almacén receptor no encontrado"));
        if (!Boolean.TRUE.equals(almacen.getEstado())) {
            throw new ReglaNegocioException("El almacén receptor no está activo");
        }

        // Bloquear o crear las existencias del almacén antes de obtener el correlativo.
        for (UUID productoId : productoIdsOrdenados) {
            inventarioService.obtenerOCrearProductoAlmacen(almacen.getId(), productoId);
        }

        // Serie después de ProductoAlmacen.
        Serie serie = serieService.resolverSerie(
                TipoDocumento.DEVOLUCION.name(), sucursal.getId());
        Long correlativo = serieService.generarSiguienteCorrelativo(
                serie.getId(), TipoDocumento.DEVOLUCION.name(), sucursal.getId());
        String numeroDev = serie.getSerie() + "-" + String.format("%06d", correlativo);

        Usuario usuario = usuarioActualService.obtenerUsuario();

        Devolucion devolucion = new Devolucion();
        devolucion.setSerie(serie);
        devolucion.setCorrelativo(correlativo);
        devolucion.setVenta(venta);
        devolucion.setAlmacen(almacen);
        devolucion.setUsuario(usuario);
        devolucion.setFechaRegistro(fechaPeruService.ahora());
        devolucion.setMotivo(request.motivo());
        devolucion.setObservaciones(request.observaciones());
        Devolucion guardada = devolucionRepository.save(devolucion);

        List<DetalleDevolucion> detallesGuardados = new ArrayList<>();
        for (var detReq : request.detalles()) {
            DetalleVenta dv = detallesVentaMap.get(detReq.detalleVentaId());
            Producto producto = productosBloqueados.get(dv.getProducto().getId());

            inventarioService.recibirDevolucion(
                    almacen.getId(),
                    producto,
                    detReq.cantidad(),
                    guardada.getId(),
                    usuario,
                    "Devolución " + numeroDev
            );

            DetalleDevolucion dd = new DetalleDevolucion();
            dd.setDevolucion(guardada);
            dd.setDetalleVenta(dv);
            dd.setCantidadRecibida(detReq.cantidad());
            detallesGuardados.add(detalleDevolucionRepository.save(dd));
        }

        auditoriaService.registrarEvento(
                "ALMACENES", "REGISTRAR_DEVOLUCION", "DEVOLUCION", guardada.getId().toString(),
                "Devolución " + numeroDev + " registrada en almacén " + almacen.getCodigo());

        return mapToResponse(guardada, detallesGuardados);
    }

    @Transactional
    public DevolucionResponse evaluarDevolucion(UUID devolucionId, EvaluarDevolucionRequest request) {
        Set<UUID> detIdsUnicos = new HashSet<>();
        for (var evalReq : request.detalles()) {
            calculoImportesService.validarEscala(evalReq.cantidadApta(), 3, "cantidadApta");
            calculoImportesService.validarEscala(evalReq.cantidadBaja(), 3, "cantidadBaja");
            if (!detIdsUnicos.add(evalReq.detalleDevolucionId())) {
                throw new ReglaNegocioException("No se permite repetir detalleDevolucionId en la evaluación: " + evalReq.detalleDevolucionId());
            }
        }

        // Orden 1: Venta -> Devolución -> DetallesDevolucion (orden UUID)
        Devolucion devRef = devolucionRepository.findByIdAndSerieSucursalId(devolucionId, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Devolución no encontrada"));
        ventaRepository.findByIdForUpdate(devRef.getVenta().getId()).filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException("Venta no encontrada"));
        Devolucion devolucion = devolucionRepository.findByIdForUpdate(devolucionId).filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("Devolución no encontrada"));

        List<UUID> idsOrdenados = detIdsUnicos.stream().sorted().toList();
        Map<UUID, DetalleDevolucion> detallesBloqueados = new HashMap<>();
        Set<UUID> productoIdsOrdenados = new TreeSet<>();
        for (UUID ddId : idsOrdenados) {
            DetalleDevolucion dd = detalleDevolucionRepository.findByIdForUpdate(ddId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Detalle de devolución no encontrado"));
            if (!dd.getDevolucion().getId().equals(devolucion.getId())) {
                throw new ReglaNegocioException("El detalle no pertenece a esta devolución");
            }
            if (dd.getFechaEvaluacion() != null) {
                throw new ReglaNegocioException("El detalle ya fue evaluado previamente");
            }
            detallesBloqueados.put(ddId, dd);
            productoIdsOrdenados.add(dd.getDetalleVenta().getProducto().getId());
        }

        // Validar todas las líneas antes de bloquear/mutar productos
        for (var evalReq : request.detalles()) {
            DetalleDevolucion dd = detallesBloqueados.get(evalReq.detalleDevolucionId());
            if (evalReq.cantidadApta().add(evalReq.cantidadBaja()).compareTo(dd.getCantidadRecibida()) != 0) {
                throw new ReglaNegocioException("La suma de apta y baja debe ser igual a la cantidad recibida");
            }
            if (evalReq.cantidadBaja().compareTo(BigDecimal.ZERO) > 0 &&
                    (evalReq.observacion() == null || evalReq.observacion().isBlank())) {
                throw new ReglaNegocioException("Debe ingresar una justificación cuando hay unidades de baja");
            }
        }

        // Orden 2: Productos ordenados por UUID
        Map<UUID, Producto> productosBloqueados = new HashMap<>();
        for (UUID prodId : productoIdsOrdenados) {
            productosBloqueados.put(prodId, productoRepository.findByIdForUpdate(prodId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado")));
        }

        // Orden 3: Sucursal y Almacén
        UUID almacenId = devolucion.getAlmacen().getId();
        UUID sucursalEvaluacionId = almacenRepository.findSucursalIdByAlmacenId(almacenId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Almacén no encontrado"));
        usuarioActualService.validarSucursal(sucursalEvaluacionId);
        sucursalRepository.findByIdForUpdate(sucursalEvaluacionId).orElseThrow();
        almacenRepository.findByIdForUpdate(almacenId).orElseThrow();
        for (UUID productoId : productoIdsOrdenados) {
            productoAlmacenRepository.findByAlmacenIdAndProductoIdForUpdate(almacenId, productoId)
                    .orElseThrow(() -> new ReglaNegocioException(
                            "No existe registro en almacén para evaluar devolución"));
        }

        Usuario usuario = usuarioActualService.obtenerUsuario();
        LocalDateTime ahora = fechaPeruService.ahora();

        for (var evalReq : request.detalles()) {
            DetalleDevolucion dd = detallesBloqueados.get(evalReq.detalleDevolucionId());
            Producto producto = productosBloqueados.get(dd.getDetalleVenta().getProducto().getId());

            inventarioService.evaluarDevolucion(
                    devolucion.getAlmacen().getId(),
                    producto,
                    evalReq.cantidadApta(),
                    evalReq.cantidadBaja(),
                    devolucion.getId(),
                    usuario,
                    evalReq.observacion()
            );

            dd.setCantidadApta(evalReq.cantidadApta());
            dd.setCantidadBaja(evalReq.cantidadBaja());
            dd.setUsuarioEvaluacion(usuario);
            dd.setFechaEvaluacion(ahora);
            dd.setObservacionEvaluacion(evalReq.observacion());
            detalleDevolucionRepository.save(dd);
        }

        auditoriaService.registrarEvento(
                "ALMACENES", "EVALUAR_DEVOLUCION", "DEVOLUCION", devolucion.getId().toString(),
                "Devolución evaluada por " + usuario.getCorreo());

        return obtenerPorId(devolucionId);
    }

    @Transactional(readOnly = true)
    public List<DevolucionResponse> listarTodas() {
        return devolucionRepository.findBySerieSucursalId(usuarioActualService.obtenerSucursalId()).stream()
                .map(d -> mapToResponse(d, detalleDevolucionRepository.findByDevolucionId(d.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public DevolucionResponse obtenerPorId(UUID id) {
        Devolucion d = devolucionRepository.findByIdAndSerieSucursalId(id, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Devolución no encontrada"));
        return mapToResponse(d, detalleDevolucionRepository.findByDevolucionId(d.getId()));
    }

    @Transactional(readOnly = true)
    public List<DevolucionResponse> listarPorVenta(UUID ventaId) {
        return devolucionRepository.findByVentaIdOrderByFechaRegistroDesc(ventaId).stream().filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId())).toList().stream()
                .map(d -> mapToResponse(d, detalleDevolucionRepository.findByDevolucionId(d.getId())))
                .toList();
    }

    private DevolucionResponse mapToResponse(Devolucion d, List<DetalleDevolucion> detalles) {
        String num = d.getSerie().getSerie() + "-" + String.format("%06d", d.getCorrelativo());
        long evaluados = detalles.stream().filter(det -> det.getFechaEvaluacion() != null).count();
        String estadoEval = evaluados == 0 ? "PENDIENTE_EVALUACION"
                : (evaluados < detalles.size() ? "EVALUACION_PARCIAL" : "EVALUADA");

        List<DevolucionResponse.DetalleDevolucionResponse> dets = detalles.stream()
                .map(det -> new DevolucionResponse.DetalleDevolucionResponse(
                        det.getId(),
                        det.getDetalleVenta().getId(),
                        det.getDetalleVenta().getProducto().getCodigoProducto(),
                        det.getDetalleVenta().getProducto().getNombre(),
                        det.getCantidadRecibida(),
                        det.getCantidadApta(),
                        det.getCantidadBaja(),
                        det.getFechaEvaluacion(),
                        det.getObservacionEvaluacion()
                )).toList();

        return new DevolucionResponse(
                d.getId(),
                num,
                d.getVenta().getId(),
                d.getAlmacen().getId(),
                d.getAlmacen().getCodigo(),
                d.getFechaRegistro(),
                d.getMotivo(),
                d.getObservaciones(),
                estadoEval,
                dets
        );
    }
}
