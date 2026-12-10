package com.bastard.isnotfound.service.notificaciones;

import com.bastard.isnotfound.dto.notificaciones.request.EmitirNotificacionRequest;
import com.bastard.isnotfound.dto.notificaciones.response.NotificacionResponse;
import com.bastard.isnotfound.dto.notificaciones.response.NotificacionUsuarioResponse;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.notificaciones.Notificacion;
import com.bastard.isnotfound.model.notificaciones.NotificacionUsuario;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.notificaciones.NotificacionRepository;
import com.bastard.isnotfound.repository.notificaciones.NotificacionUsuarioRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.seguridad.PoliticaPrivilegiosService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class NotificacionService {

    private final NotificacionRepository notificacionRepository;
    private final NotificacionUsuarioRepository notificacionUsuarioRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioActualService usuarioActualService;
    private final FechaPeruService fechaPeruService;
    private final PoliticaPrivilegiosService privilegios;

    public static boolean estaBajo(boolean activo, BigDecimal disponible, BigDecimal minimo) {
        if (!activo) {
            return false;
        }
        BigDecimal disp = disponible != null ? disponible : BigDecimal.ZERO;
        BigDecimal min = minimo != null ? minimo : BigDecimal.ZERO;
        return disp.compareTo(min) <= 0;
    }

    @Transactional
    public NotificacionResponse emitirNotificacion(EmitirNotificacionRequest request) {
        Usuario actor = privilegios.bloquearEmpresa("USUARIOS");
        if (!privilegios.esAdministradorEfectivo(actor, privilegios.obtenerCatalogo())) {
            throw new AccessDeniedException("Solo el administrador puede emitir notificaciones manuales");
        }
        return crearNotificacionInterna(request, true);
    }

    @Transactional
    public void notificarCruceStockBajo(Producto producto, boolean bajoAntes, boolean bajoDespues, BigDecimal disponibleDespues, BigDecimal stockMinimo) {
        if (producto == null || bajoAntes || !bajoDespues) {
            return;
        }
        String titulo = "Alerta de Stock Bajo: " + producto.getCodigoProducto();
        String detalle = "El producto '" + producto.getNombre() + "' descendió a "
                + disponibleDespues + " unidades disponibles (mínimo configurado: " + stockMinimo + ").";
        crearNotificacionInterna(new EmitirNotificacionRequest(titulo, detalle, "AL", null), false);
    }

    private NotificacionResponse crearNotificacionInterna(EmitirNotificacionRequest request, boolean esManual) {
        List<Usuario> elegibles = usuarioRepository.findActivosConModuloYSucursal("NOTIFICACIONES", usuarioActualService.obtenerSucursalId());
        Map<UUID, Usuario> mapaElegibles = new LinkedHashMap<>();
        for (Usuario u : elegibles) {
            mapaElegibles.put(u.getId(), u);
        }

        List<Usuario> destinatariosFinales = new ArrayList<>();
        if (request.destinatarioIds() != null && !request.destinatarioIds().isEmpty()) {
            Set<UUID> unicos = new LinkedHashSet<>(request.destinatarioIds());
            for (UUID id : unicos) {
                Usuario u = mapaElegibles.get(id);
                if (u == null) {
                    throw new ReglaNegocioException("El destinatario " + id + " no existe, está inactivo o no tiene permiso NOTIFICACIONES");
                }
                destinatariosFinales.add(u);
            }
        } else {
            destinatariosFinales.addAll(elegibles);
        }

        if (destinatariosFinales.isEmpty()) {
            if (esManual) {
                throw new ReglaNegocioException("No existen usuarios activos con el módulo NOTIFICACIONES");
            }
            return null;
        }

        Notificacion notificacion = new Notificacion();
        notificacion.setSucursal(usuarioActualService.obtenerSucursal());
        notificacion.setTitulo(request.titulo().trim());
        notificacion.setDescripcion(request.descripcion());
        notificacion.setTipo(
                request.tipo() != null && !request.tipo().isBlank() ? request.tipo().trim().toUpperCase() : "IN");
        notificacion.setFechaNotificacion(fechaPeruService.ahora());
        Notificacion notificacionGuardada = notificacionRepository.save(notificacion);

        for (Usuario usuario : destinatariosFinales) {
            NotificacionUsuario nu = new NotificacionUsuario();
            nu.setNotificacion(notificacionGuardada);
            nu.setUsuario(usuario);
            nu.setLeida(false);
            nu.setFechaLectura(null);
            notificacionUsuarioRepository.save(nu);
        }

        return convertirNotificacionAResponse(notificacionGuardada);
    }

    @Transactional(readOnly = true)
    public List<NotificacionUsuarioResponse> listarPorUsuario(UUID usuarioId, Boolean soloNoLeidas) {
        if (!usuarioActualService.obtenerUsuarioId().equals(usuarioId)) throw new RecursoNoEncontradoException("Usuario no encontrado");
        List<NotificacionUsuario> lista = Boolean.TRUE.equals(soloNoLeidas)
                ? notificacionUsuarioRepository.findByUsuarioIdAndLeida(usuarioId, false)
                : notificacionUsuarioRepository.findByUsuarioId(usuarioId);
        return convertirListNotificacionUsuarioAResponse(lista.stream().filter(this::esLocal).toList());
    }

    @Transactional
    public void marcarComoLeida(UUID notificacionUsuarioId, UUID usuarioId) {
        if (!usuarioActualService.obtenerUsuarioId().equals(usuarioId)) throw new RecursoNoEncontradoException("Usuario no encontrado");
        NotificacionUsuario nu = notificacionUsuarioRepository.findByIdAndUsuarioId(notificacionUsuarioId, usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Notificación de usuario no encontrada con ID: " + notificacionUsuarioId));
        if (!esLocal(nu)) throw new RecursoNoEncontradoException("Notificación no encontrada");
        if (!Boolean.TRUE.equals(nu.getLeida())) {
            nu.setLeida(true);
            nu.setFechaLectura(fechaPeruService.ahora());
            notificacionUsuarioRepository.save(nu);
        }
    }

    @Transactional
    public void marcarTodasComoLeidas(UUID usuarioId) {
        if (!usuarioActualService.obtenerUsuarioId().equals(usuarioId)) throw new RecursoNoEncontradoException("Usuario no encontrado");
        List<NotificacionUsuario> noLeidas = notificacionUsuarioRepository.findByUsuarioIdAndLeida(usuarioId, false);
        LocalDateTime ahora = fechaPeruService.ahora();
        for (NotificacionUsuario nu : noLeidas) {
            if (!esLocal(nu)) continue;
            nu.setLeida(true);
            nu.setFechaLectura(ahora);
            notificacionUsuarioRepository.save(nu);
        }
    }

    private boolean esLocal(NotificacionUsuario nu) {
        return nu.getNotificacion().getSucursal() != null && usuarioActualService.pertenece(nu.getNotificacion().getSucursal().getId());
    }

    public NotificacionResponse convertirNotificacionAResponse(Notificacion n) {
        return new NotificacionResponse(
                n.getId(),
                n.getTitulo(),
                n.getDescripcion(),
                n.getTipo(),
                n.getFechaNotificacion());
    }

    public NotificacionUsuarioResponse convertirNotificacionUsuarioAResponse(NotificacionUsuario nu) {
        return new NotificacionUsuarioResponse(
                nu.getId(),
                nu.getNotificacion().getId(),
                nu.getNotificacion().getTitulo(),
                nu.getNotificacion().getDescripcion(),
                nu.getNotificacion().getTipo(),
                nu.getNotificacion().getFechaNotificacion(),
                nu.getLeida(),
                nu.getFechaLectura());
    }

    public List<NotificacionUsuarioResponse> convertirListNotificacionUsuarioAResponse(
            List<NotificacionUsuario> lista) {
        List<NotificacionUsuarioResponse> responses = new ArrayList<>();
        for (NotificacionUsuario nu : lista) {
            responses.add(convertirNotificacionUsuarioAResponse(nu));
        }
        return responses;
    }
}
