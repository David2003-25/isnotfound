package com.bastard.isnotfound.service.auditoria;

import com.bastard.isnotfound.model.auditoria.AuditoriaEvento;
import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.auditoria.AuditoriaEventoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditoriaService {

    private final AuditoriaEventoRepository auditoriaEventoRepository;

    public AuditoriaEvento registrarEvento(
        Usuario usuario,
        Sesion sesion,
        String modulo,
        String accion,
        String entidad,
        String entidadId,
        String descripcion
    ) {
        AuditoriaEvento evento = new AuditoriaEvento();
        evento.setUsuario(usuario);
        evento.setSesion(sesion);
        evento.setModulo(modulo);
        evento.setAccion(accion);
        evento.setEntidad(entidad);
        evento.setEntidadId(entidadId);
        evento.setDescripcion(descripcion);
        evento.setFecha(LocalDateTime.now());
        return auditoriaEventoRepository.save(evento);
    }

    public List<AuditoriaEvento> listarTodos() {
        return auditoriaEventoRepository.findAll();
    }

    public List<AuditoriaEvento> listarPorUsuario(UUID usuarioId) {
        return auditoriaEventoRepository.findByUsuarioIdOrderByFechaDesc(usuarioId);
    }

    public List<AuditoriaEvento> listarPorModulo(String modulo) {
        return auditoriaEventoRepository.findByModuloOrderByFechaDesc(modulo);
    }

    public List<AuditoriaEvento> listarPorEntidad(String entidad, String entidadId) {
        return auditoriaEventoRepository.findByEntidadAndEntidadIdOrderByFechaDesc(entidad, entidadId);
    }

    public List<AuditoriaEvento> listarPorRangoFechas(LocalDateTime inicio, LocalDateTime fin) {
        return auditoriaEventoRepository.findByFechaBetweenOrderByFechaDesc(inicio, fin);
    }
}

