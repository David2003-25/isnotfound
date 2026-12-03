package com.bastard.isnotfound.service.auditoria;

import com.bastard.isnotfound.model.auditoria.AuditoriaEvento;
import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.auditoria.AuditoriaEventoRepository;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AuditoriaService {

    private final AuditoriaEventoRepository auditoriaEventoRepository;
    private final UsuarioActualService usuarioActualService;
    private final FechaPeruService fechaPeruService;

    @Transactional
    public AuditoriaEvento registrarEvento(
            String modulo,
            String accion,
            String entidad,
            String entidadId,
            String descripcion) {
        Usuario usuario = usuarioActualService.obtenerUsuario();
        Sesion sesion = usuarioActualService.obtenerSesion();

        return registrarEvento(
                usuario,
                sesion,
                modulo,
                accion,
                entidad,
                entidadId,
                descripcion);
    }

    @Transactional
    public AuditoriaEvento registrarEvento(
            Usuario usuario,
            Sesion sesion,
            String modulo,
            String accion,
            String entidad,
            String entidadId,
            String descripcion) {
        if (usuario == null || sesion == null) {
            throw new IllegalStateException(
                    "El evento requiere un usuario y una sesión");
        }

        if (usuario.getId() == null ||
                sesion.getUsuario() == null ||
                !Objects.equals(
                        usuario.getId(),
                        sesion.getUsuario().getId())) {

            throw new IllegalStateException(
                    "La sesión no pertenece al usuario de auditoría");
        }

        return guardarEvento(
                usuario,
                sesion,
                modulo,
                accion,
                entidad,
                entidadId,
                descripcion);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AuditoriaEvento registrarFalloAutenticacion(
            Usuario usuario,
            String modulo,
            String accion,
            String entidad,
            String entidadId,
            String descripcion) {
        return guardarEvento(
                usuario,
                null,
                modulo,
                accion,
                entidad,
                entidadId,
                descripcion);
    }

    private AuditoriaEvento guardarEvento(
            Usuario usuario,
            Sesion sesion,
            String modulo,
            String accion,
            String entidad,
            String entidadId,
            String descripcion) {
        AuditoriaEvento evento = new AuditoriaEvento();

        evento.setUsuario(usuario);
        evento.setSucursal(usuario != null ? usuario.getSucursal() : null);
        evento.setSesion(sesion);
        evento.setModulo(modulo);
        evento.setAccion(accion);
        evento.setEntidad(entidad);
        evento.setEntidadId(entidadId);
        evento.setDescripcion(descripcion);
        evento.setFecha(fechaPeruService.ahora());

        return auditoriaEventoRepository.save(evento);
    }

    @Transactional(readOnly = true)
    public List<AuditoriaEvento> listarTodos() {
        return auditoriaEventoRepository.findAll().stream().filter(e -> e.getSucursal() != null && usuarioActualService.pertenece(e.getSucursal().getId())).toList();
    }

    @Transactional(readOnly = true)
    public List<AuditoriaEvento> listarPorUsuario(UUID usuarioId) {
        return auditoriaEventoRepository.findByUsuarioIdOrderByFechaDesc(usuarioId).stream().filter(e -> e.getSucursal() != null && usuarioActualService.pertenece(e.getSucursal().getId())).toList();
    }

    @Transactional(readOnly = true)
    public List<AuditoriaEvento> listarPorModulo(String modulo) {
        return auditoriaEventoRepository.findByModuloOrderByFechaDesc(modulo).stream().filter(e -> e.getSucursal() != null && usuarioActualService.pertenece(e.getSucursal().getId())).toList();
    }

    @Transactional(readOnly = true)
    public List<AuditoriaEvento> listarPorEntidad(String entidad, String entidadId) {
        return auditoriaEventoRepository.findByEntidadAndEntidadIdOrderByFechaDesc(entidad, entidadId).stream().filter(e -> e.getSucursal() != null && usuarioActualService.pertenece(e.getSucursal().getId())).toList();
    }

    @Transactional(readOnly = true)
    public List<AuditoriaEvento> listarPorRangoFechas(LocalDateTime inicio, LocalDateTime fin) {
        return auditoriaEventoRepository.findByFechaBetweenOrderByFechaDesc(inicio, fin).stream().filter(e -> e.getSucursal() != null && usuarioActualService.pertenece(e.getSucursal().getId())).toList();
    }
}
