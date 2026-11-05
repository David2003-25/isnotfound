package com.bastard.isnotfound.service.notificaciones;

import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.notificaciones.Notificacion;
import com.bastard.isnotfound.model.notificaciones.NotificacionUsuario;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.notificaciones.NotificacionRepository;
import com.bastard.isnotfound.repository.notificaciones.NotificacionUsuarioRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificacionService {

    private final NotificacionRepository notificacionRepository;
    private final NotificacionUsuarioRepository notificacionUsuarioRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoRepository productoRepository;

    // RN080: Notificación asignable a varios usuarios
    public Notificacion emitirNotificacion(
        String titulo,
        String descripcion,
        String tipo,
        List<UUID> destinatarioIds
    ) {
        Notificacion notificacion = new Notificacion();
        notificacion.setTitulo(titulo.trim());
        notificacion.setDescripcion(descripcion);
        notificacion.setTipo(tipo != null ? tipo.trim() : "IN");
        notificacion.setFechaNotificacion(LocalDateTime.now());

        Notificacion notificacionGuardada = notificacionRepository.save(notificacion);

        if (destinatarioIds != null) {
            for (UUID usuarioId : destinatarioIds) {
                // RN084: Una notificación no podrá asignarse dos veces al mismo usuario
                if (!notificacionUsuarioRepository.existsByNotificacionIdAndUsuarioId(notificacionGuardada.getId(), usuarioId)) {
                    Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
                    if (usuario != null) {
                        NotificacionUsuario nu = new NotificacionUsuario();
                        nu.setNotificacion(notificacionGuardada);
                        nu.setUsuario(usuario);
                        nu.setLeida(false); // RN081: estado individual no leída
                        nu.setFechaLectura(null);
                        notificacionUsuarioRepository.save(nu);
                    }
                }
            }
        }

        return notificacionGuardada;
    }

    // RN085: Alerta automática de bajo stock
    public void verificarYNotificarBajoStock(UUID productoId, List<UUID> usuariosComprasIds) {
        Producto producto = productoRepository.findById(productoId).orElse(null);
        if (producto == null) return;

        BigDecimal stockDisponible = producto.getStockFisico()
            .subtract(producto.getStockReservado())
            .subtract(producto.getStockRevision());

        if (stockDisponible.compareTo(producto.getStockMinimo()) <= 0) {
            String titulo = "Alerta de Stock Bajo: " + producto.getCodigoProducto();
            String detalle = "El producto '" + producto.getNombre() + "' tiene un stock disponible de "
                + stockDisponible + " unidades, alcanzando el umbral mínimo de " + producto.getStockMinimo() + ".";

            emitirNotificacion(titulo, detalle, "AL", usuariosComprasIds);
        }
    }

    // RN081, RN082: Consulta no cambia estado automáticamente
    public List<NotificacionUsuario> listarPorUsuario(UUID usuarioId, Boolean soloNoLeidas) {
        return Boolean.TRUE.equals(soloNoLeidas)
            ? notificacionUsuarioRepository.findByUsuarioIdAndLeida(usuarioId, false)
            : notificacionUsuarioRepository.findByUsuarioId(usuarioId);
    }

    // RN083: El usuario debe marcar explícitamente como leída
    public void marcarComoLeida(UUID notificacionUsuarioId) {
        NotificacionUsuario nu = notificacionUsuarioRepository.findById(notificacionUsuarioId)
            .orElseThrow(() -> new IllegalArgumentException("Notificación de usuario no encontrada con ID: " + notificacionUsuarioId));

        nu.setLeida(true);
        nu.setFechaLectura(LocalDateTime.now());
        notificacionUsuarioRepository.save(nu);
    }

    public void marcarTodasComoLeidas(UUID usuarioId) {
        List<NotificacionUsuario> noLeidas = notificacionUsuarioRepository.findByUsuarioIdAndLeida(usuarioId, false);
        LocalDateTime ahora = LocalDateTime.now();
        for (NotificacionUsuario nu : noLeidas) {
            nu.setLeida(true);
            nu.setFechaLectura(ahora);
            notificacionUsuarioRepository.save(nu);
        }
    }
}

