package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.seguridad.Permiso;
import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.seguridad.PermisoRepository;
import com.bastard.isnotfound.repository.seguridad.SesionRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final SucursalRepository sucursalRepository;
    private final PermisoRepository permisoRepository;
    private final SesionRepository sesionRepository;
    private final PasswordEncoder passwordEncoder;

    public Usuario registrarUsuario(
        UUID sucursalId,
        String nombre,
        String apellido,
        String correo,
        String passwordPlana,
        Set<UUID> permisoIds
    ) {
        if (usuarioRepository.existsByCorreo(correo)) {
            throw new IllegalArgumentException("Ya existe un usuario registrado con el correo: " + correo);
        }

        Sucursal sucursal = sucursalRepository.findById(sucursalId)
            .orElseThrow(() -> new IllegalArgumentException("Sucursal no encontrada con ID: " + sucursalId));

        Usuario usuario = new Usuario();
        usuario.setSucursal(sucursal);
        usuario.setNombre(nombre);
        usuario.setApellido(apellido);
        usuario.setCorreo(correo.toLowerCase().trim());
        usuario.setPasswordHash(passwordEncoder.encode(passwordPlana));
        usuario.setEstado(true);

        if (permisoIds != null && !permisoIds.isEmpty()) {
            List<Permiso> permisos = permisoRepository.findAllById(permisoIds);
            usuario.setPermisos(new HashSet<>(permisos));
        }

        return usuarioRepository.save(usuario);
    }

    public Usuario actualizarUsuario(
        UUID usuarioId,
        String nombre,
        String apellido,
        Set<UUID> permisoIds
    ) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con ID: " + usuarioId));

        if (nombre != null && !nombre.isBlank()) {
            usuario.setNombre(nombre);
        }
        if (apellido != null && !apellido.isBlank()) {
            usuario.setApellido(apellido);
        }
        if (permisoIds != null) {
            List<Permiso> permisos = permisoRepository.findAllById(permisoIds);
            usuario.setPermisos(new HashSet<>(permisos));
        }

        return usuarioRepository.save(usuario);
    }

    public void actualizarPassword(UUID usuarioId, String nuevaPasswordPlana) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con ID: " + usuarioId));

        usuario.setPasswordHash(passwordEncoder.encode(nuevaPasswordPlana));
        usuarioRepository.save(usuario);
    }

    @Transactional
    public void desactivarUsuario(UUID usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con ID: " + usuarioId));

        usuario.setEstado(false);
        usuarioRepository.save(usuario);

        // RN006: Al desactivar un usuario se deben invalidar todas sus sesiones activas
        List<Sesion> sesionesActivas = sesionRepository.findByUsuarioIdAndEstadoTrue(usuarioId);
        for (Sesion sesion : sesionesActivas) {
            sesion.setEstado(false);
            sesion.setUltimaActividad(LocalDateTime.now());
            sesionRepository.save(sesion);
        }
    }

    public void reactivarUsuario(UUID usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con ID: " + usuarioId));

        usuario.setEstado(true);
        usuarioRepository.save(usuario);
    }

    public Usuario obtenerPorId(UUID usuarioId) {
        return usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con ID: " + usuarioId));
    }

    public Optional<Usuario> obtenerPorCorreo(String correo) {
        return usuarioRepository.findByCorreo(correo.toLowerCase().trim());
    }

    public List<Usuario> listarTodos() {
        return usuarioRepository.findAll();
    }

    public List<Usuario> listarPorSucursal(UUID sucursalId) {
        return usuarioRepository.findBySucursalId(sucursalId);
    }

    public List<Usuario> listarPorEstado(Boolean estado) {
        return usuarioRepository.findByEstado(estado);
    }

    public List<Usuario> buscarPorTexto(String texto) {
        return usuarioRepository.findByNombreContainingIgnoreCaseOrApellidoContainingIgnoreCaseOrCorreoContainingIgnoreCase(
            texto, texto, texto
        );
    }
}

