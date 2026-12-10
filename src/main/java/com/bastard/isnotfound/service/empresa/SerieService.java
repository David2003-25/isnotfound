package com.bastard.isnotfound.service.empresa;

import com.bastard.isnotfound.dto.empresa.request.CrearSerieRequest;
import com.bastard.isnotfound.dto.empresa.response.SerieResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.exception.ConfiguracionSerieException;
import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.enums.TipoDocumento;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.facturacion.ComprobanteRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.seguridad.PoliticaPrivilegiosService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class SerieService {

    private final SerieRepository serieRepository;
    private final SucursalRepository sucursalRepository;
    private final ComprobanteRepository comprobanteRepository;
    private final AlmacenRepository almacenRepository;
    private final UsuarioActualService usuarioActualService;
    private final AuditoriaService auditoriaService;
    private final PoliticaPrivilegiosService privilegios;

    @Transactional
    public SerieResponse registrarSerie(CrearSerieRequest request) {
        return registrarSerieInterna(request, null);
    }

    @Transactional
    public SerieResponse sustituirSerie(UUID anteriorId, CrearSerieRequest request) {
        return registrarSerieInterna(request, Objects.requireNonNull(anteriorId));
    }

    private SerieResponse registrarSerieInterna(CrearSerieRequest request, UUID anteriorId) {
        if (request.correlativoInicial() != null && request.correlativoInicial() != 0L) throw new ReglaNegocioException("El correlativo inicial debe ser cero");
        privilegios.bloquearEmpresa("EMPRESA");
        UUID empresaId = usuarioActualService.obtenerEmpresaId();
        UUID sucursalId = request.sucursalId();
        if (anteriorId != null) {
            UUID sucursalAnteriorId = obtenerSucursalDeSerie(anteriorId, empresaId);
            if (sucursalId != null && !sucursalId.equals(sucursalAnteriorId)) {
                usuarioActualService.validarSucursalDeEmpresa(sucursalId);
                throw new ReglaNegocioException("La serie sustituta debe pertenecer a la sucursal de la serie anterior");
            }
            sucursalId = sucursalAnteriorId;
        } else if (sucursalId == null) {
            sucursalId = usuarioActualService.obtenerSucursalId();
        }
        Sucursal sucursal = bloquearSucursal(sucursalId, empresaId);
        String serieTexto = request.serie().trim().toUpperCase(Locale.ROOT);
        String tipoDoc = validarTipoDocumento(request.tipoDocumento());
        if (serieRepository.existsByTipoDocumentoAndSerie(tipoDoc, serieTexto)) {
            throw new RecursoDuplicadoException("Ya existe una serie registrada para este tipo de documento: " + serieTexto);
        }

        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException("No se puede registrar una serie en una sucursal inactiva");
        }

        if (!serieTexto.matches("[A-Z0-9]{1,12}")) throw new ReglaNegocioException("Código de serie inválido");
        var activas = serieRepository.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursal.getId(), tipoDoc);
        if (activas.size() > 1) throw new ReglaNegocioException("Configuración de series ambigua");
        if (anteriorId != null && (activas.isEmpty() || !activas.getFirst().getId().equals(anteriorId))) {
            throw new RecursoDuplicadoException("La serie anterior debe seguir activa y corresponder al tipo de la sustituta");
        }
        if (!activas.isEmpty()) {
            if (anteriorId == null) throw new RecursoDuplicadoException("Ya existe una serie activa para " + tipoDoc);
            Serie anterior = serieRepository.findByIdForUpdate(activas.getFirst().getId()).orElseThrow();
            anterior.setEstado(false);
            serieRepository.saveAndFlush(anterior);
            auditoriaService.registrarEvento("EMPRESA", "DESACTIVAR", "Serie", anterior.getId().toString(), "Serie sustituida " + anterior.getSerie());
        }
        Serie serie = new Serie();
        serie.setSucursal(sucursal);
        serie.setTipoDocumento(tipoDoc);
        serie.setSerie(serieTexto);
        serie.setUltimoCorrelativo(0L);
        serie.setEstado(true);

        Serie guardada;
        try {
            guardada = serieRepository.saveAndFlush(serie);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            // También cubre dos sucursales intentando registrar el mismo código documental.
            throw new RecursoDuplicadoException("La serie entra en conflicto con una configuración existente");
        }
        auditoriaService.registrarEvento("EMPRESA", "CREAR", "Serie", guardada.getId().toString(),
                "Serie registrada " + tipoDoc + " " + serieTexto);
        return convertirSerieAResponse(guardada);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void bloquearSeriesOrdenadas(Collection<UUID> serieIds) {
        if (serieIds == null || serieIds.isEmpty()) {
            return;
        }
        List<UUID> ordenados = serieIds.stream().filter(Objects::nonNull).distinct().sorted().toList();
        for (UUID id : ordenados) {
            serieRepository.findByIdForUpdate(id).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la serie con ID: " + id));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Long generarSiguienteCorrelativo(UUID serieId, String tipoEsperado, UUID sucursalEsperadaId) {
        if (tipoEsperado == null || tipoEsperado.isBlank()) {
            throw new ReglaNegocioException("El tipo de documento esperado es obligatorio para generar correlativo");
        }
        if (sucursalEsperadaId == null) {
            throw new ReglaNegocioException("La sucursal emisora es obligatoria para generar correlativo");
        }
        Serie serie = serieRepository.findByIdForUpdate(serieId).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la serie con ID: " + serieId));
        if (!Boolean.TRUE.equals(serie.getEstado())) {
            throw new ReglaNegocioException("La serie seleccionada no está activa: " + serie.getSerie());
        }
        if (!Boolean.TRUE.equals(serie.getSucursal().getEstado())) {
            throw new ReglaNegocioException("La sucursal de la serie está inactiva: " + serie.getSerie());
        }
        if (!tipoEsperado.equalsIgnoreCase(serie.getTipoDocumento())) {
            throw new ReglaNegocioException("La serie " + serie.getSerie() + " no corresponde al tipo " + tipoEsperado);
        }
        if (!serie.getSucursal().getId().equals(sucursalEsperadaId)) {
            throw new ReglaNegocioException("La serie " + serie.getSerie() + " no pertenece a la sucursal emisora");
        }
        Long siguiente = Math.addExact(serie.getUltimoCorrelativo(), 1L);
        serie.setUltimoCorrelativo(siguiente);
        serieRepository.save(serie);
        return siguiente;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Serie resolverSerie(String tipoDocumento, UUID sucursalId) {
        usuarioActualService.validarSucursal(sucursalId);
        String tipoNorm = validarTipoDocumento(tipoDocumento);
        // Las operaciones comerciales ya bloquean la sucursal antes de resolver series.
        Sucursal sucursal = sucursalRepository.findByIdForUpdate(sucursalId).orElseThrow();
        if (!Boolean.TRUE.equals(sucursal.getEstado())) throw new ReglaNegocioException("Sucursal inactiva");
        List<Serie> elegibles = serieRepository.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursalId, tipoNorm);
        if (elegibles.size() != 1) throw new ConfiguracionSerieException("Debe configurar una única serie activa para " + tipoNorm + " en su sucursal");
        return elegibles.getFirst();
    }

    @Transactional
    public void desactivarSerie(UUID serieId) {
        privilegios.bloquearEmpresa("EMPRESA");
        UUID empresaId = usuarioActualService.obtenerEmpresaId();
        bloquearSucursal(obtenerSucursalDeSerie(serieId, empresaId), empresaId);
        Serie serie = bloquearSerie(serieId);
        serie.setEstado(false);
        serieRepository.save(serie);
        auditoriaService.registrarEvento("EMPRESA", "DESACTIVAR", "Serie", serie.getId().toString(),
                "Serie desactivada " + serie.getTipoDocumento() + " " + serie.getSerie());
    }

    @Transactional
    public void reactivarSerie(UUID serieId) {
        privilegios.bloquearEmpresa("EMPRESA");
        UUID empresaId = usuarioActualService.obtenerEmpresaId();
        Sucursal sucursal = bloquearSucursal(obtenerSucursalDeSerie(serieId, empresaId), empresaId);
        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException("No se puede reactivar una serie de una sucursal inactiva");
        }
        Serie serie = bloquearSerie(serieId);
        if (serieRepository.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursal.getId(), serie.getTipoDocumento()).stream().anyMatch(s -> !s.getId().equals(serieId))) {
            throw new RecursoDuplicadoException("Ya existe una serie activa para " + serie.getTipoDocumento());
        }
        serie.setEstado(true);
        serieRepository.save(serie);
        auditoriaService.registrarEvento("EMPRESA", "ACTIVAR", "Serie", serie.getId().toString(),
                "Serie reactivada " + serie.getTipoDocumento() + " " + serie.getSerie());
    }

    @Transactional(readOnly = true)
    public SerieResponse obtenerPorId(UUID serieId) {
        return serieRepository.findByIdAndSucursalEmpresaId(serieId, usuarioActualService.obtenerEmpresaId())
                .map(this::convertirSerieAResponse)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la serie con ID: " + serieId));
    }

    @Transactional(readOnly = true)
    public List<SerieResponse> listarPorSucursal(UUID sucursalId) {
        usuarioActualService.validarSucursalDeEmpresa(sucursalId);
        return serieRepository.findBySucursalId(sucursalId).stream()
                .map(this::convertirSerieAResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SerieResponse> listarActivasPorTipo(UUID sucursalId, String tipoDocumento) {
        return listarActivasPorTipo(sucursalId, tipoDocumento, null, null);
    }

    @Transactional(readOnly = true)
    public List<SerieResponse> listarActivasPorTipo(UUID sucursalId, String tipoDocumento, UUID facturaId, UUID almacenId) {
        usuarioActualService.validarSucursal(sucursalId);
        Sucursal sucursal = sucursalRepository.findById(sucursalId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada con ID: " + sucursalId));
        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException("La sucursal está inactiva");
        }
        String tipoNorm = validarTipoDocumento(tipoDocumento);
        validarContextoSerie(sucursalId, tipoNorm, facturaId, almacenId);
        return serieRepository.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursalId, tipoNorm).stream()
                .map(this::convertirSerieAResponse)
                .toList();
    }

    private UUID obtenerSucursalDeSerie(UUID serieId, UUID empresaId) {
        return serieRepository.findSucursalIdBySerieIdAndEmpresaId(serieId, empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la serie con ID: " + serieId));
    }

    private Sucursal bloquearSucursal(UUID sucursalId, UUID empresaId) {
        return sucursalRepository.findByIdAndEmpresaIdForUpdate(sucursalId, empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada con ID: " + sucursalId));
    }

    private Serie bloquearSerie(UUID serieId) {
        return serieRepository.findByIdForUpdate(serieId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró la serie con ID: " + serieId));
    }

    private void validarContextoSerie(UUID sucursalId, String tipoNorm, UUID facturaId, UUID almacenId) {
        usuarioActualService.validarSucursal(sucursalId);
        var auth = usuarioActualService.obtenerPrincipal();
        Set<String> mods = auth.autoridades().stream()
                .map(a -> a.getAuthority())
                .collect(java.util.stream.Collectors.toSet());
        boolean administra = mods.contains("EMPRESA");
        boolean permitido = administra || switch (tipoNorm) {
            case "PEDIDO", "COMPRA" -> mods.contains("COMPRAS");
            case "PROFORMA", "VENTA", "FACTURA", "NOTA_CREDITO", "NOTA_DEBITO" -> mods.contains("VENTAS");
            case "GRE" -> mods.contains("VENTAS") || mods.contains("ALMACENES");
            case "TRASLADO", "DEVOLUCION" -> mods.contains("ALMACENES");
            default -> false;
        };
        if (!permitido) {
            throw new AccessDeniedException("No tiene autorización para consultar series del tipo " + tipoNorm);
        }

        boolean nota = "NOTA_CREDITO".equals(tipoNorm) || "NOTA_DEBITO".equals(tipoNorm);
        boolean logistico = "GRE".equals(tipoNorm) || "TRASLADO".equals(tipoNorm) || "DEVOLUCION".equals(tipoNorm);
        if ((!nota && facturaId != null) || (!logistico && almacenId != null)) {
            throw new ReglaNegocioException("El contexto indicado no corresponde al tipo de documento");
        }
        if (nota) {
            if (facturaId == null) {
                if (!administra) throw new ReglaNegocioException("Debe indicar la factura original");
                return;
            }
            var factura = comprobanteRepository.findByIdAndSerieSucursalId(facturaId, usuarioActualService.obtenerSucursalId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Factura no encontrada"));
            if (!"FACTURA".equals(factura.getSerie().getTipoDocumento())) {
                throw new ReglaNegocioException("El comprobante indicado no es una factura");
            }
            if (!factura.getSerie().getSucursal().getId().equals(sucursalId)) {
                throw new AccessDeniedException("La sucursal no corresponde a la factura original");
            }
        } else if (logistico) {
            if (almacenId == null) {
                if (!administra) throw new ReglaNegocioException("Debe indicar el almacén de la operación");
                return;
            }
            var almacen = almacenRepository.findById(almacenId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Almacén no encontrado"));
            if (!almacen.getSucursal().getId().equals(sucursalId)) {
                throw new AccessDeniedException("La sucursal no corresponde al almacén indicado");
            }
            if (!Boolean.TRUE.equals(almacen.getEstado())) {
                throw new ReglaNegocioException("El almacén indicado está inactivo");
            }
        } else if (!administra) {
            var usuario = usuarioActualService.obtenerUsuario();
            if (!usuario.getSucursal().getId().equals(sucursalId)) {
                throw new AccessDeniedException("Solo puede consultar series de su sucursal para " + tipoNorm);
            }
        }
    }

    private String validarTipoDocumento(String tipoDocumento) {
        if (tipoDocumento == null || tipoDocumento.isBlank()) {
            throw new ReglaNegocioException("El tipo de documento es obligatorio");
        }
        try {
            return TipoDocumento.valueOf(tipoDocumento.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException ex) {
            throw new ReglaNegocioException("Tipo de documento no permitido: " + tipoDocumento);
        }
    }

    private SerieResponse convertirSerieAResponse(Serie serie) {
        return new SerieResponse(
                serie.getId(),
                serie.getSucursal().getId(),
                serie.getSucursal().getNombre(),
                serie.getTipoDocumento(),
                serie.getSerie(),
                serie.getUltimoCorrelativo(),
                serie.getEstado());
    }
}
