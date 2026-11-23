package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.dto.seguridad.request.ActualizarUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.response.UsuarioResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.seguridad.RolRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final SucursalRepository sucursalRepository;
    private final PasswordEncoder passwordEncoder;
    private final RolRepository rolRepository;

    public UsuarioResponse registrarUsuario(CrearUsuarioRequest usuarioRequest) {
        if (usuarioRepository.existsByCorreo(usuarioRequest.correo().toLowerCase().trim())) {
            throw new RecursoDuplicadoException("Correo ya registrado en el sistema");
        }

        Sucursal sucursal = sucursalRepository.findById(usuarioRequest.sucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontro la sucursal"));

        Rol rol = rolRepository.findById(usuarioRequest.rolId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontro el rol"));
        Usuario usuario = crearUsuario(usuarioRequest, sucursal, rol);
        usuarioRepository.save(usuario);
        return convertirUsuarioAResponse(usuario);
    }

    public void actualizarUsuario(ActualizarUsuarioRequest usuarioRequest) {

        Usuario usuario = usuarioRepository.findById(usuarioRequest.usuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Usuario no encontrado con ID: " + usuarioRequest.usuarioId()));

        if (usuarioRequest.nombre() != null && !usuarioRequest.nombre().isBlank()) {
            usuario.setNombre(usuarioRequest.nombre());
        }
        if (usuarioRequest.apellido() != null && !usuarioRequest.apellido().isBlank()) {
            usuario.setApellido(usuarioRequest.apellido());
        }
        if (usuarioRequest.sucursalId() != null) {
            Sucursal sucursal = sucursalRepository.findById(usuarioRequest.sucursalId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("No se encontro la sucursal"));
            usuario.setSucursal(sucursal);
        }
        if (usuarioRequest.correo() != null && !usuarioRequest.correo().isBlank()) {
            String correo = usuarioRequest.correo().toLowerCase().trim();
            if (usuarioRepository.existsByCorreoAndIdNot(correo, usuarioRequest.usuarioId())) {
                throw new RecursoDuplicadoException("Correo ya registrado en el sistema");
            }
            usuario.setCorreo(correo);
        }
        if (usuarioRequest.rolId() != null) {
            Rol rol = rolRepository.findById(usuarioRequest.rolId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("No se encontro el rol"));
            usuario.setRol(rol);
        }

        usuarioRepository.save(usuario);
    }

    public void actualizarPassword(UUID usuarioId, String nuevaPasswordPlana) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));

        usuario.setPasswordHash(passwordEncoder.encode(nuevaPasswordPlana));
        usuarioRepository.save(usuario);
    }

    @Transactional
    public void desactivarUsuario(UUID usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado con ID: " + usuarioId));

        usuario.setEstado(false);
        usuarioRepository.save(usuario);
    }

    public void reactivarUsuario(UUID usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));

        usuario.setEstado(true);
        usuarioRepository.save(usuario);
    }

    public UsuarioResponse obtenerPorId(UUID usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado"));
        return convertirUsuarioAResponse(usuario);
    }

    public UsuarioResponse obtenerPorCorreo(String correo) {
        Usuario usuario = usuarioRepository.findByCorreo(correo.toLowerCase().trim()).orElseThrow(
                () -> new RecursoNoEncontradoException("Usuario no encontrado"));
        return convertirUsuarioAResponse(usuario);
    }

    public List<UsuarioResponse> listarTodos() {
        List<Usuario> usuarios = usuarioRepository.findAll();
        return convertirListAResponse(usuarios);
    }

    public List<UsuarioResponse> listarPorSucursal(UUID sucursalId) {
        List<Usuario> usuarios = usuarioRepository.findBySucursalId(sucursalId);
        return convertirListAResponse(usuarios);
    }

    public List<UsuarioResponse> listarPorEstado(Boolean estado) {
        List<Usuario> usuarios = usuarioRepository.findByEstado(estado);
        return convertirListAResponse(usuarios);
    }

    public List<UsuarioResponse> buscarPorTexto(String texto) {
        List<Usuario> usuarios = usuarioRepository
                .findByNombreContainingIgnoreCaseOrApellidoContainingIgnoreCaseOrCorreoContainingIgnoreCase(
                        texto, texto, texto);
        return convertirListAResponse(usuarios);
    }

    public Usuario crearUsuario(CrearUsuarioRequest usuarioRequest, Sucursal sucursal, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setSucursal(sucursal);
        usuario.setNombre(usuarioRequest.nombre());
        usuario.setApellido(usuarioRequest.apellido());
        usuario.setCorreo(usuarioRequest.correo().toLowerCase().trim());
        usuario.setPasswordHash(passwordEncoder.encode(usuarioRequest.passwordPlana()));
        usuario.setEstado(true);
        usuario.setRol(rol);
        return usuario;
    }

    public UsuarioResponse convertirUsuarioAResponse(Usuario usuario) {
        return new UsuarioResponse(usuario.getSucursal().getNombre(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getCorreo(),
                usuario.getRol().getNombre());
    }

    public List<UsuarioResponse> convertirListAResponse(List<Usuario> usuarios) {
        List<UsuarioResponse> usuarioResponses = new ArrayList<>();
        for (Usuario usuario : usuarios) {
            UsuarioResponse usuarioResponse = new UsuarioResponse(usuario.getSucursal().getNombre(),
                    usuario.getNombre(),
                    usuario.getApellido(),
                    usuario.getCorreo(),
                    usuario.getRol().getNombre());
            usuarioResponses.add(usuarioResponse);
        }
        return usuarioResponses;
    }
}
