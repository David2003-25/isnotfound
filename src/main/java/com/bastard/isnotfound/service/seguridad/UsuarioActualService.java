package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.seguridad.SesionRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UsuarioActualService {

    private final UsuarioRepository usuarioRepository;
    private final SesionRepository sesionRepository;
    private final SucursalRepository sucursalRepository;

    public SesionAutenticada obtenerPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof SesionAutenticada sesion)) {
            throw new AuthenticationCredentialsNotFoundException("No hay sesión autenticada en el contexto");
        }
        return sesion;
    }

    public UUID obtenerUsuarioId() {
        return obtenerPrincipal().idUsuario();
    }

    public String obtenerJti() {
        return obtenerPrincipal().jti();
    }

    public Usuario obtenerUsuario() {
        UUID id = obtenerUsuarioId();
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario autenticado no encontrado"));
    }

    public Sesion obtenerSesion() {
        String jti = obtenerJti();
        return sesionRepository.findByJti(jti)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sesión autenticada no encontrada"));
    }

    public UUID obtenerSucursalId() { return obtenerSucursal().getId(); }

    public boolean pertenece(UUID sucursalId) {
        return sucursalId != null && sucursalId.equals(obtenerSucursalId());
    }

    public void validarSucursal(UUID sucursalId) {
        if (!pertenece(sucursalId)) throw new RecursoNoEncontradoException("Recurso no encontrado en la sucursal actual");
    }

    public Sucursal obtenerSucursal() {
        return obtenerUsuario().getSucursal();
    }

    public UUID obtenerEmpresaId() {
        return obtenerSucursal().getEmpresa().getId();
    }

    public boolean tieneAutoridad(String codigo) {
        return obtenerPrincipal().autoridades().stream().anyMatch(autoridad -> codigo.equals(autoridad.getAuthority()));
    }

    public void validarEmpresa(UUID empresaId) {
        if (!obtenerEmpresaId().equals(empresaId)) {
            throw new RecursoNoEncontradoException("Empresa no encontrada");
        }
    }

    public Sucursal validarSucursalDeEmpresa(UUID sucursalId) {
        return sucursalRepository.findByIdAndEmpresaId(sucursalId, obtenerEmpresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada con ID: " + sucursalId));
    }
}
