package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.dto.seguridad.request.ActualizarUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.response.SesionResponse;
import com.bastard.isnotfound.dto.seguridad.response.UsuarioResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.seguridad.RolRepository;
import com.bastard.isnotfound.repository.seguridad.SesionRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final SucursalRepository sucursalRepository;
    private final PasswordEncoder passwordEncoder;
    private final RolRepository rolRepository;
    private final SesionRepository sesionRepository;
    private final UsuarioActualService usuarioActualService;
    private final AuditoriaService auditoriaService;

    @Transactional
    public UsuarioResponse registrarUsuario(CrearUsuarioRequest usuarioRequest) {
        if (usuarioRequest.sucursalId() != null) usuarioActualService.validarSucursal(usuarioRequest.sucursalId());
        String correo = usuarioRequest.correo().toLowerCase().trim();
        if (usuarioRepository.existsByCorreo(correo)) {
            throw new RecursoDuplicadoException("Correo ya registrado en el sistema");
        }

        Sucursal sucursal = sucursalRepository.findById(usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontro la sucursal"));
        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException("No se puede asignar un usuario a una sucursal inactiva");
        }

        Rol rol = rolRepository.findById(usuarioRequest.rolId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontro el rol"));

        Usuario actor = usuarioActualService.obtenerUsuario();
        validarPrivilegiosSobreRol(actor, rol);

        Usuario usuario = crearUsuario(usuarioRequest, sucursal, rol);
        usuarioRepository.save(usuario);

        auditoriaService.registrarEvento("USUARIOS", "CREAR", "Usuario", usuario.getId().toString(),
                "Usuario registrado: " + usuario.getCorreo());

        usuarioActualService.validarSucursal(usuario.getSucursal().getId());
        return convertirUsuarioAResponse(usuario);
    }

    @Transactional
    public void actualizarUsuario(ActualizarUsuarioRequest usuarioRequest) {
        Usuario actor = usuarioActualService.obtenerUsuario();
        Usuario usuario = usuarioRepository.findByIdForUpdate(usuarioRequest.usuarioId()).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException(
                        "Usuario no encontrado con ID: " + usuarioRequest.usuarioId()));

        validarPrivilegiosSobreObjetivo(actor, usuario);

        if (usuarioRequest.nombre() != null && !usuarioRequest.nombre().isBlank()) {
            usuario.setNombre(usuarioRequest.nombre().trim());
        }
        if (usuarioRequest.apellido() != null && !usuarioRequest.apellido().isBlank()) {
            usuario.setApellido(usuarioRequest.apellido().trim());
        }
        if (usuarioRequest.sucursalId() != null) {
            usuarioActualService.validarSucursal(usuarioRequest.sucursalId());
            Sucursal sucursal = sucursalRepository.findById(usuarioActualService.obtenerSucursalId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("No se encontro la sucursal"));
            if (!Boolean.TRUE.equals(sucursal.getEstado())) {
                throw new ReglaNegocioException("La sucursal seleccionada está inactiva");
            }
            usuario.setSucursal(sucursal);
        }
        if (usuarioRequest.correo() != null && !usuarioRequest.correo().isBlank()) {
            String correo = usuarioRequest.correo().toLowerCase().trim();
            if (usuarioRepository.existsByCorreoAndIdNot(correo, usuarioRequest.usuarioId())) {
                throw new RecursoDuplicadoException("Correo ya registrado en el sistema");
            }
            usuario.setCorreo(correo);
        }
        if (usuarioRequest.rolId() != null && !usuarioRequest.rolId().equals(usuario.getRol().getId())) {
            if (actor.getId().equals(usuario.getId()) && !Boolean.TRUE.equals(actor.getRol().getEsAdministrador())) {
                throw new AccessDeniedException("No puedes modificar tu propio rol");
            }
            Rol rolActual = rolRepository.findByIdForUpdate(usuario.getRol().getId()).orElse(usuario.getRol());
            if (Boolean.TRUE.equals(rolActual.getEsAdministrador()) && Boolean.TRUE.equals(usuario.getEstado())) {
                long activosAdmin = usuarioRepository.countByRolEsAdministradorTrueAndSucursalIdAndEstadoTrue(usuario.getSucursal().getId());
                if (activosAdmin <= 1) {
                    throw new ReglaNegocioException("No se puede quitar el rol administrador al último administrador operativo");
                }
            }
            Rol nuevoRol = rolRepository.findById(usuarioRequest.rolId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("No se encontro el rol"));
            validarPrivilegiosSobreRol(actor, nuevoRol);
            usuario.setRol(nuevoRol);
        }

        usuarioRepository.save(usuario);
        auditoriaService.registrarEvento("USUARIOS", "ACTUALIZAR", "Usuario", usuario.getId().toString(),
                "Usuario actualizado: " + usuario.getCorreo());
    }

    @Transactional
    public void actualizarPassword(UUID usuarioId, String nuevaPasswordPlana) {
        if (nuevaPasswordPlana == null || nuevaPasswordPlana.isBlank() || nuevaPasswordPlana.length() < 6) {
            throw new ReglaNegocioException("La contraseña debe tener al menos 6 caracteres");
        }
        Usuario actor = usuarioActualService.obtenerUsuario();
        Usuario usuario = usuarioRepository.findByIdForUpdate(usuarioId).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));

        validarPrivilegiosSobreObjetivo(actor, usuario);

        usuario.setPasswordHash(passwordEncoder.encode(nuevaPasswordPlana));
        usuarioRepository.save(usuario);
        sesionRepository.revocarSesionesPorUsuario(usuarioId);

        auditoriaService.registrarEvento("USUARIOS", "CAMBIAR_PASSWORD", "Usuario", usuario.getId().toString(),
                "Contraseña actualizada y sesiones revocadas para: " + usuario.getCorreo());
    }

    @Transactional
    public void desactivarUsuario(UUID usuarioId) {
        Usuario actor = usuarioActualService.obtenerUsuario();
        Usuario usuario = usuarioRepository.findByIdForUpdate(usuarioId).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado con ID: " + usuarioId));

        validarPrivilegiosSobreObjetivo(actor, usuario);

        Rol rol = rolRepository.findByIdForUpdate(usuario.getRol().getId()).orElse(usuario.getRol());
        if (Boolean.TRUE.equals(rol.getEsAdministrador()) && Boolean.TRUE.equals(usuario.getEstado())) {
            long activosAdmin = usuarioRepository.countByRolEsAdministradorTrueAndSucursalIdAndEstadoTrue(usuario.getSucursal().getId());
            if (activosAdmin <= 1) {
                throw new ReglaNegocioException("No se puede desactivar al último administrador operativo");
            }
        }

        usuario.setEstado(false);
        usuarioRepository.save(usuario);
        sesionRepository.revocarSesionesPorUsuario(usuarioId);

        auditoriaService.registrarEvento("USUARIOS", "DESACTIVAR", "Usuario", usuario.getId().toString(),
                "Usuario desactivado y sesiones revocadas: " + usuario.getCorreo());
    }

    @Transactional
    public void reactivarUsuario(UUID usuarioId) {
        Usuario actor = usuarioActualService.obtenerUsuario();
        Usuario usuario = usuarioRepository.findByIdForUpdate(usuarioId).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));

        validarPrivilegiosSobreObjetivo(actor, usuario);

        if (!Boolean.TRUE.equals(usuario.getSucursal().getEstado())) {
            throw new ReglaNegocioException("No se puede reactivar el usuario porque su sucursal está inactiva");
        }

        usuario.setEstado(true);
        usuarioRepository.save(usuario);

        auditoriaService.registrarEvento("USUARIOS", "REACTIVAR", "Usuario", usuario.getId().toString(),
                "Usuario reactivado: " + usuario.getCorreo());
    }

    @Transactional(readOnly = true)
    public List<SesionResponse> listarSesiones(UUID usuarioId) {
        Usuario actor = usuarioActualService.obtenerUsuario();
        Usuario objetivo = usuarioRepository.findById(usuarioId).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        validarPrivilegiosSobreObjetivo(actor, objetivo);

        return sesionRepository.findByUsuarioIdOrderByFechaInicioDesc(usuarioId).stream()
                .map(s -> new SesionResponse(
                        s.getId(), s.getUsuario().getId(), s.getFechaInicio(),
                        s.getFechaVencimiento(), s.getIp(), s.getUserAgent(), s.getRevocado()))
                .toList();
    }

    @Transactional
    public void revocarSesion(UUID sesionId) {
        Usuario actor = usuarioActualService.obtenerUsuario();
        Sesion sesion = sesionRepository.findById(sesionId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sesión no encontrada"));
        validarPrivilegiosSobreObjetivo(actor, sesion.getUsuario());

        sesion.setRevocado(true);
        sesionRepository.save(sesion);

        auditoriaService.registrarEvento("USUARIOS", "REVOCAR_SESION", "Sesion", sesionId.toString(),
                "Sesión revocada administrativamente para usuario: " + sesion.getUsuario().getCorreo());
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtenerPorId(UUID usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        usuarioActualService.validarSucursal(usuario.getSucursal().getId());
        return convertirUsuarioAResponse(usuario);
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtenerPorCorreo(String correo) {
        Usuario usuario = usuarioRepository.findByCorreo(correo.toLowerCase().trim()).orElseThrow(
                () -> new RecursoNoEncontradoException("Usuario no encontrado"));
        usuarioActualService.validarSucursal(usuario.getSucursal().getId());
        return convertirUsuarioAResponse(usuario);
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarTodos() {
        return convertirListAResponse(usuarioRepository.findBySucursalId(usuarioActualService.obtenerSucursalId()));
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarPorSucursal(UUID sucursalId) {
        usuarioActualService.validarSucursal(sucursalId);
        return convertirListAResponse(usuarioRepository.findBySucursalId(sucursalId));
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarPorEstado(Boolean estado) {
        return convertirListAResponse(usuarioRepository.findByEstado(estado).stream().filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).toList());
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> buscarPorTexto(String texto) {
        List<Usuario> usuarios = usuarioRepository
                .findByNombreContainingIgnoreCaseOrApellidoContainingIgnoreCaseOrCorreoContainingIgnoreCase(
                        texto, texto, texto);
        return convertirListAResponse(usuarios.stream().filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).toList());
    }

    private void validarPrivilegiosSobreObjetivo(Usuario actor, Usuario objetivo) {
        usuarioActualService.validarSucursal(objetivo.getSucursal().getId());
        boolean actorAdmin = Boolean.TRUE.equals(actor.getRol().getEsAdministrador());
        boolean objetivoAdmin = Boolean.TRUE.equals(objetivo.getRol().getEsAdministrador());
        if (objetivoAdmin && !actorAdmin) {
            throw new AccessDeniedException("No tienes privilegios para administrar una cuenta administradora");
        }
    }

    private void validarPrivilegiosSobreRol(Usuario actor, Rol rolDestino) {
        boolean actorAdmin = Boolean.TRUE.equals(actor.getRol().getEsAdministrador());
        if (actorAdmin) {
            return;
        }
        if (Boolean.TRUE.equals(rolDestino.getEsAdministrador())) {
            throw new AccessDeniedException("Solo un administrador puede asignar el rol administrador");
        }
        Set<UUID> modulosActor = actor.getRol().getModulos().stream()
                .map(Modulo::getId).collect(Collectors.toSet());
        for (Modulo m : rolDestino.getModulos()) {
            if (!modulosActor.contains(m.getId())) {
                throw new AccessDeniedException("No puedes asignar un rol con módulos fuera de tus autoridades: " + m.getCodigo());
            }
        }
    }

    public Usuario crearUsuario(CrearUsuarioRequest usuarioRequest, Sucursal sucursal, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setSucursal(sucursal);
        usuario.setNombre(usuarioRequest.nombre().trim());
        usuario.setApellido(usuarioRequest.apellido().trim());
        usuario.setCorreo(usuarioRequest.correo().toLowerCase().trim());
        usuario.setPasswordHash(passwordEncoder.encode(usuarioRequest.passwordPlana()));
        usuario.setEstado(true);
        usuario.setRol(rol);
        return usuario;
    }

    public UsuarioResponse convertirUsuarioAResponse(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getSucursal().getId(),
                usuario.getSucursal().getNombre(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getCorreo(),
                usuario.getRol().getId(),
                usuario.getRol().getNombre(),
                usuario.getEstado());
    }

    public List<UsuarioResponse> convertirListAResponse(List<Usuario> usuarios) {
        List<UsuarioResponse> usuarioResponses = new ArrayList<>();
        for (Usuario usuario : usuarios) {
            usuarioResponses.add(convertirUsuarioAResponse(usuario));
        }
        return usuarioResponses;
    }
}
