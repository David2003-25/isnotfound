package com.bastard.isnotfound.service.logistica;

import com.bastard.isnotfound.dto.logistica.request.RegistrarTrasladoRequest;
import com.bastard.isnotfound.dto.logistica.response.GuiaRemisionResponse;
import com.bastard.isnotfound.dto.logistica.response.TrasladoResponse;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.empresa.Empresa;
import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.enums.TipoDocumento;
import com.bastard.isnotfound.model.inventario.Almacen;
import com.bastard.isnotfound.model.logistica.DetalleTraslado;
import com.bastard.isnotfound.model.logistica.Traslado;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.inventario.ProductoAlmacenRepository;
import com.bastard.isnotfound.repository.logistica.DetalleGuiaRemisionRepository;
import com.bastard.isnotfound.repository.logistica.DetalleTrasladoRepository;
import com.bastard.isnotfound.repository.logistica.GuiaRemisionRepository;
import com.bastard.isnotfound.repository.logistica.TrasladoRepository;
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
public class TrasladoService {

    private final TrasladoRepository trasladoRepository;
    private final DetalleTrasladoRepository detalleTrasladoRepository;
    private final GuiaRemisionRepository guiaRemisionRepository;
    private final DetalleGuiaRemisionRepository detalleGuiaRemisionRepository;
    private final AlmacenRepository almacenRepository;
    private final SucursalRepository sucursalRepository;
    private final ProductoRepository productoRepository;
    private final ProductoAlmacenRepository productoAlmacenRepository;
    private final SerieService serieService;
    private final EmpresaRepository empresaRepository;
    private final InventarioService inventarioService;
    private final GuiaRemisionService guiaRemisionService;
    private final UsuarioActualService usuarioActualService;
    private final CalculoImportesService calculoImportesService;
    private final AuditoriaService auditoriaService;
    private final FechaPeruService fechaPeruService;

    @Transactional
    public TrasladoResponse registrarTraslado(RegistrarTrasladoRequest request) {
        if (request.almacenOrigenId().equals(request.almacenDestinoId())) {
            throw new ReglaNegocioException("El almacén origen y destino deben ser distintos");
        }

        // Validar duplicidad de productos y escalas antes de bloquear/mutar
        Set<UUID> productosUnicos = new HashSet<>();
        Map<UUID, BigDecimal> cantidadesOrdenadas = new TreeMap<>();
        for (var detReq : request.detalles()) {
            calculoImportesService.validarEscala(detReq.cantidad(), 3, "cantidad");
            if (!productosUnicos.add(detReq.productoId())) {
                throw new ReglaNegocioException("No se permite repetir productoId en el mismo traslado: " + detReq.productoId());
            }
            cantidadesOrdenadas.put(detReq.productoId(), detReq.cantidad());
        }

        // Orden 2: Productos ordenados por UUID
        Map<UUID, Producto> productosBloqueados = new HashMap<>();
        for (UUID prodId : cantidadesOrdenadas.keySet()) {
            productosBloqueados.put(prodId, productoRepository.findByIdForUpdate(prodId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado: " + prodId)));
        }

        // Orden 3: Sucursales ordenadas por UUID, luego Almacenes ordenados por UUID
        UUID sucursalOrigenId = almacenRepository.findSucursalIdByAlmacenId(request.almacenOrigenId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Almacén origen no encontrado"));
        UUID sucursalDestinoId = almacenRepository.findSucursalIdByAlmacenId(request.almacenDestinoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Almacén destino no encontrado"));

        usuarioActualService.validarSucursal(sucursalOrigenId);
        usuarioActualService.validarSucursal(sucursalDestinoId);
        List<UUID> sucursalesOrdenadas = List.of(sucursalOrigenId, sucursalDestinoId)
                .stream().distinct().sorted().toList();
        for (UUID sucId : sucursalesOrdenadas) {
            var suc = sucursalRepository.findByIdForUpdate(sucId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada: " + sucId));
            if (!Boolean.TRUE.equals(suc.getEstado())) {
                throw new ReglaNegocioException("Las sucursales de origen y destino deben estar activas");
            }
        }

        UUID primero = request.almacenOrigenId().compareTo(request.almacenDestinoId()) < 0
                ? request.almacenOrigenId() : request.almacenDestinoId();
        UUID segundo = primero.equals(request.almacenOrigenId())
                ? request.almacenDestinoId() : request.almacenOrigenId();
        Almacen lock1 = almacenRepository.findByIdForUpdate(primero).orElseThrow();
        Almacen lock2 = almacenRepository.findByIdForUpdate(segundo).orElseThrow();
        Almacen origen = lock1.getId().equals(request.almacenOrigenId()) ? lock1 : lock2;
        Almacen destino = lock1.getId().equals(request.almacenDestinoId()) ? lock1 : lock2;

        if (!Boolean.TRUE.equals(origen.getEstado()) || !Boolean.TRUE.equals(destino.getEstado())) {
            throw new ReglaNegocioException("Ambos almacenes deben estar activos");
        }

        // Bloquear todos los pares almacén-producto antes de las series.
        // Orden: almacén por UUID y después producto por UUID.
        for (UUID almacenId : List.of(primero, segundo)) {
            for (var entry : cantidadesOrdenadas.entrySet()) {
                if (almacenId.equals(origen.getId())) {
                    var pa = productoAlmacenRepository
                            .findByAlmacenIdAndProductoIdForUpdate(almacenId, entry.getKey())
                            .orElseThrow(() -> new ReglaNegocioException("Sin existencias en almacén origen para: "
                                    + productosBloqueados.get(entry.getKey()).getNombre()));
                    BigDecimal utilizable = pa.getStockFisico().subtract(pa.getStockRevision());
                    if (utilizable.compareTo(entry.getValue()) < 0) {
                        throw new ReglaNegocioException("Stock utilizable insuficiente en origen para: "
                                + productosBloqueados.get(entry.getKey()).getNombre());
                    }
                } else {
                    inventarioService.obtenerOCrearProductoAlmacen(almacenId, entry.getKey());
                }
            }
        }

        // Series de traslado y GRE bloqueadas en orden UUID antes de incrementar.
        Serie serieTraslado = serieService.resolverSerie(
                TipoDocumento.TRASLADO.name(), origen.getSucursal().getId());
        Serie serieGre = serieService.resolverSerie(
                TipoDocumento.GRE.name(), origen.getSucursal().getId());
        serieService.bloquearSeriesOrdenadas(List.of(serieTraslado.getId(), serieGre.getId()));

        Empresa empresa = empresaRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("No existe configuración de empresa"));
        Usuario usuario = usuarioActualService.obtenerUsuario();

        Long corrTraslado = serieService.generarSiguienteCorrelativo(
                serieTraslado.getId(), TipoDocumento.TRASLADO.name(), origen.getSucursal().getId());
        String numeroTraslado = serieTraslado.getSerie() + "-" + String.format("%06d", corrTraslado);

        Traslado traslado = new Traslado();
        traslado.setSerie(serieTraslado);
        traslado.setCorrelativo(corrTraslado);
        traslado.setAlmacenOrigen(origen);
        traslado.setAlmacenDestino(destino);
        traslado.setUsuario(usuario);
        traslado.setFechaRegistro(fechaPeruService.ahora());
        traslado.setObservaciones(request.observaciones());
        Traslado guardado = trasladoRepository.save(traslado);

        List<DetalleTraslado> detallesTraslado = new ArrayList<>();
        for (var detReq : request.detalles()) {
            Producto producto = productosBloqueados.get(detReq.productoId());

            inventarioService.trasladar(
                    origen.getId(),
                    destino.getId(),
                    producto,
                    detReq.cantidad(),
                    guardado.getId(),
                    usuario,
                    "Traslado " + numeroTraslado
            );

            DetalleTraslado dt = new DetalleTraslado();
            dt.setTraslado(guardado);
            dt.setProducto(producto);
            dt.setCantidad(detReq.cantidad());
            detallesTraslado.add(detalleTrasladoRepository.save(dt));
        }

        GuiaRemisionResponse greResp = guiaRemisionService.generarGreTraslado(
                guardado,
                serieGre,
                origen,
                destino,
                empresa,
                usuario,
                request.modalidadTransporte(),
                request.transportistaRuc(),
                request.transportistaRazonSocial(),
                request.placaVehiculo(),
                request.conductorDni(),
                request.conductorNombre(),
                request.conductorLicencia(),
                request.observaciones(),
                detallesTraslado
        );

        auditoriaService.registrarEvento(
                "ALMACENES", "TRASLADAR", "TRASLADO", guardado.getId().toString(),
                "Traslado " + numeroTraslado + " de " + origen.getCodigo() + " a " + destino.getCodigo());

        return mapToResponse(guardado, detallesTraslado, greResp);
    }

    @Transactional(readOnly = true)
    public List<TrasladoResponse> listarTodos() {
        return trasladoRepository.findBySerieSucursalId(usuarioActualService.obtenerSucursalId()).stream().map(t -> {
            List<DetalleTraslado> dets = detalleTrasladoRepository.findByTrasladoId(t.getId());
            GuiaRemisionResponse gre = guiaRemisionRepository.findByTrasladoId(t.getId())
                    .map(g -> guiaRemisionService.mapToResponse(g, detalleGuiaRemisionRepository.findByGuiaRemisionId(g.getId())))
                    .orElse(null);
            return mapToResponse(t, dets, gre);
        }).toList();
    }

    @Transactional(readOnly = true)
    public TrasladoResponse obtenerPorId(UUID id) {
        Traslado t = trasladoRepository.findByIdAndSerieSucursalId(id, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Traslado no encontrado"));
        List<DetalleTraslado> dets = detalleTrasladoRepository.findByTrasladoId(t.getId());
        GuiaRemisionResponse gre = guiaRemisionRepository.findByTrasladoId(t.getId())
                .map(g -> guiaRemisionService.mapToResponse(g, detalleGuiaRemisionRepository.findByGuiaRemisionId(g.getId())))
                .orElse(null);
        return mapToResponse(t, dets, gre);
    }

    private TrasladoResponse mapToResponse(Traslado t, List<DetalleTraslado> detalles, GuiaRemisionResponse gre) {
        String num = t.getSerie().getSerie() + "-" + String.format("%06d", t.getCorrelativo());
        List<TrasladoResponse.DetalleTrasladoResponse> dets = detalles.stream()
                .map(d -> new TrasladoResponse.DetalleTrasladoResponse(
                        d.getId(),
                        d.getProducto().getId(),
                        d.getProducto().getCodigoProducto(),
                        d.getProducto().getNombre(),
                        d.getCantidad()
                )).toList();

        return new TrasladoResponse(
                t.getId(),
                num,
                t.getAlmacenOrigen().getId(),
                t.getAlmacenOrigen().getCodigo(),
                t.getAlmacenDestino().getId(),
                t.getAlmacenDestino().getCodigo(),
                t.getFechaRegistro(),
                t.getObservaciones(),
                gre,
                dets
        );
    }
}
