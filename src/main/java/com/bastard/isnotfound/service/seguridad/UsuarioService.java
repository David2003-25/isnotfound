package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.dto.seguridad.request.ActualizarUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.response.SesionResponse;
import com.bastard.isnotfound.dto.seguridad.response.UsuarioResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.seguridad.RolRepository;
import com.bastard.isnotfound.repository.seguridad.SesionRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final SucursalRepository sucursalRepository;
    private final AlmacenRepository almacenRepository;
    private final PasswordEncoder passwordEncoder;
    private final RolRepository rolRepository;
    private final SesionRepository sesionRepository;
    private final UsuarioActualService usuarioActualService;
    private final AuditoriaService auditoriaService;
    private final PoliticaPrivilegiosService privilegios;

    @Transactional
    public UsuarioResponse registrarUsuario(CrearUsuarioRequest usuarioRequest) {
        Usuario actor = privilegios.bloquearEmpresa("USUARIOS");
        UUID empresaId = actor.getSucursal().getEmpresa().getId();
        String correo = usuarioRequest.correo().toLowerCase().trim();
        if (usuarioRepository.existsByCorreo(correo)) {
            throw new RecursoDuplicadoException("Correo ya registrado en el sistema");
        }

        UUID sucursalId = usuarioRequest.sucursalId() != null
                ? usuarioRequest.sucursalId() : actor.getSucursal().getId();
        Sucursal sucursal = bloquearSucursalActiva(sucursalId, empresaId);

        Rol rol = obtenerRolDelegable(actor, usuarioRequest.rolId());

        Usuario usuario = crearUsuario(usuarioRequest, sucursal, rol);
        usuarioRepository.save(usuario);

        auditoriaService.registrarEvento("USUARIOS", "CREAR", "Usuario", usuario.getId().toString(),
                "Usuario registrado: " + usuario.getCorreo());

        return convertirUsuarioAResponse(usuario);
    }

    @Transactional
    public void actualizarUsuario(ActualizarUsuarioRequest usuarioRequest) {
        Usuario actor = privilegios.bloquearEmpresa("USUARIOS");
        UUID empresaId = actor.getSucursal().getEmpresa().getId();
        Usuario usuario = bloquearUsuarioDelegable(actor, usuarioRequest.usuarioId(), empresaId);
        boolean cambiaRol = usuarioRequest.rolId() != null && !usuarioRequest.rolId().equals(usuario.getRol().getId());
        Set<UUID> catalogo = cambiaRol ? privilegios.obtenerCatalogo() : Set.of();
        boolean eraAdministrador = cambiaRol && privilegios.esAdministradorEfectivo(usuario, catalogo);

        if (usuarioRequest.nombre() != null && !usuarioRequest.nombre().isBlank()) {
            usuario.setNombre(usuarioRequest.nombre().trim());
        }
        if (usuarioRequest.apellido() != null && !usuarioRequest.apellido().isBlank()) {
            usuario.setApellido(usuarioRequest.apellido().trim());
        }
        UUID sucursalAnteriorId = usuario.getSucursal().getId();
        boolean cambiaSucursal = usuarioRequest.sucursalId() != null
                && !usuarioRequest.sucursalId().equals(sucursalAnteriorId);
        if (usuarioRequest.sucursalId() != null) {
            usuario.setSucursal(bloquearSucursalActiva(usuarioRequest.sucursalId(), empresaId));
        }
        if (usuarioRequest.correo() != null && !usuarioRequest.correo().isBlank()) {
            String correo = usuarioRequest.correo().toLowerCase().trim();
            if (usuarioRepository.existsByCorreoAndIdNot(correo, usuarioRequest.usuarioId())) {
                throw new RecursoDuplicadoException("Correo ya registrado en el sistema");
            }
            usuario.setCorreo(correo);
        }
        if (cambiaRol) {
            usuario.setRol(obtenerRolDelegable(actor, usuarioRequest.rolId()));
        }

        usuarioRepository.save(usuario);
        if (eraAdministrador && !privilegios.esAdministradorEfectivo(usuario, catalogo)) {
            usuarioRepository.flush();
            privilegios.validarAdministradorRestante(empresaId, catalogo);
        }
        if (cambiaSucursal) {
            sesionRepository.revocarSesionesPorUsuario(usuario.getId());
            // El usuario ya no puede ser responsable de almacenes de la sucursal anterior.
            almacenRepository.desvincularResponsableDeSucursal(usuario.getId(), sucursalAnteriorId);
        }
        auditoriaService.registrarEvento("USUARIOS", "ACTUALIZAR", "Usuario", usuario.getId().toString(),
                "Usuario actualizado: " + usuario.getCorreo());
    }

    @Transactional
    public void actualizarPassword(UUID usuarioId, String nuevaPasswordPlana) {
        if (nuevaPasswordPlana == null || nuevaPasswordPlana.isBlank() || nuevaPasswordPlana.length() < 6) {
            throw new ReglaNegocioException("La contraseña debe tener al menos 6 caracteres");
        }
        Usuario actor = privilegios.bloquearEmpresa("USUARIOS");
        Usuario usuario = bloquearUsuarioDelegable(actor, usuarioId, actor.getSucursal().getEmpresa().getId());

        usuario.setPasswordHash(passwordEncoder.encode(nuevaPasswordPlana));
        usuarioRepository.save(usuario);
        sesionRepository.revocarSesionesPorUsuario(usuarioId);

        auditoriaService.registrarEvento("USUARIOS", "CAMBIAR_PASSWORD", "Usuario", usuario.getId().toString(),
                "Contraseña actualizada y sesiones revocadas para: " + usuario.getCorreo());
    }

    @Transactional
    public void desactivarUsuario(UUID usuarioId) {
        Usuario actor = privilegios.bloquearEmpresa("USUARIOS");
        UUID empresaId = actor.getSucursal().getEmpresa().getId();
        Usuario usuario = bloquearUsuarioDelegable(actor, usuarioId, empresaId);
        Set<UUID> catalogo = privilegios.obtenerCatalogo();
        boolean eraAdministrador = privilegios.esAdministradorEfectivo(usuario, catalogo);

        usuario.setEstado(false);
        usuarioRepository.save(usuario);
        if (eraAdministrador) {
            usuarioRepository.flush();
            privilegios.validarAdministradorRestante(empresaId, catalogo);
        }
        sesionRepository.revocarSesionesPorUsuario(usuarioId);

        auditoriaService.registrarEvento("USUARIOS", "DESACTIVAR", "Usuario", usuario.getId().toString(),
                "Usuario desactivado y sesiones revocadas: " + usuario.getCorreo());
    }

    @Transactional
    public void reactivarUsuario(UUID usuarioId) {
        Usuario actor = privilegios.bloquearEmpresa("USUARIOS");
        Usuario usuario = bloquearUsuarioDelegable(actor, usuarioId, actor.getSucursal().getEmpresa().getId());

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
        Usuario objetivo = usuarioRepository.findByIdAndSucursalEmpresaId(usuarioId, actor.getSucursal().getEmpresa().getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        privilegios.validarDelegacion(actor.getRol(), objetivo.getRol().getModulos());

        return sesionRepository.findByUsuarioIdOrderByFechaInicioDesc(usuarioId).stream()
                .map(s -> new SesionResponse(
                        s.getId(), s.getUsuario().getId(), s.getFechaInicio(),
                        s.getFechaVencimiento(), s.getIp(), s.getUserAgent(), s.getRevocado()))
                .toList();
    }

    @Transactional
    public void revocarSesion(UUID sesionId) {
        Usuario actor = privilegios.bloquearEmpresa("USUARIOS");
        Sesion sesion = sesionRepository.findById(sesionId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sesión no encontrada"));
        if (!actor.getSucursal().getEmpresa().getId().equals(sesion.getUsuario().getSucursal().getEmpresa().getId())) {
            throw new RecursoNoEncontradoException("Sesión no encontrada");
        }
        privilegios.validarDelegacion(actor.getRol(), sesion.getUsuario().getRol().getModulos());

        sesion.setRevocado(true);
        sesionRepository.save(sesion);

        auditoriaService.registrarEvento("USUARIOS", "REVOCAR_SESION", "Sesion", sesionId.toString(),
                "Sesión revocada administrativamente para usuario: " + sesion.getUsuario().getCorreo());
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtenerPorId(UUID usuarioId) {
        Usuario usuario = usuarioRepository.findByIdAndSucursalEmpresaId(usuarioId, usuarioActualService.obtenerEmpresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        return convertirUsuarioAResponse(usuario);
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtenerPorCorreo(String correo) {
        Usuario usuario = usuarioRepository.findByCorreoAndSucursalEmpresaId(
                correo.toLowerCase().trim(), usuarioActualService.obtenerEmpresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        return convertirUsuarioAResponse(usuario);
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarTodos() {
        return convertirListAResponse(usuarioRepository.findBySucursalEmpresaId(usuarioActualService.obtenerEmpresaId()));
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarPorSucursal(UUID sucursalId) {
        usuarioActualService.validarSucursalDeEmpresa(sucursalId);
        return convertirListAResponse(usuarioRepository.findBySucursalId(sucursalId));
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarPorEstado(Boolean estado) {
        return convertirListAResponse(usuarioRepository.findBySucursalEmpresaIdAndEstado(usuarioActualService.obtenerEmpresaId(), estado));
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> buscarPorTexto(String texto) {
        String patron = "%" + texto.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return convertirListAResponse(usuarioRepository.buscarEnEmpresa(usuarioActualService.obtenerEmpresaId(), patron));
    }

    private Usuario bloquearUsuarioDelegable(Usuario actor, UUID usuarioId, UUID empresaId) {
        Usuario objetivo = usuarioRepository.findByIdAndSucursalEmpresaIdForUpdate(usuarioId, empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        privilegios.validarDelegacion(actor.getRol(), objetivo.getRol().getModulos());
        return objetivo;
    }

    private Rol obtenerRolDelegable(Usuario actor, UUID rolId) {
        Rol rol = rolRepository.findById(rolId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el rol"));
        privilegios.validarDelegacion(actor.getRol(), rol.getModulos());
        return rol;
    }

    private Sucursal bloquearSucursalActiva(UUID sucursalId, UUID empresaId) {
        Sucursal sucursal = sucursalRepository.findByIdAndEmpresaIdForUpdate(sucursalId, empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada con ID: " + sucursalId));
        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException("No se puede asignar un usuario a una sucursal inactiva");
        }
        return sucursal;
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
