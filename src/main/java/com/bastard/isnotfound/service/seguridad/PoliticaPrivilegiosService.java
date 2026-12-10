package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PoliticaPrivilegiosService {

    private final EmpresaRepository empresaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ModuloRepository moduloRepository;
    private final UsuarioActualService usuarioActualService;

    @Transactional(propagation = Propagation.MANDATORY)
    public Usuario bloquearEmpresa(String autoridad) {
        // La consulta escalar no carga al actor ni sus permisos antes de esperar el bloqueo.
        UUID empresaId = usuarioRepository.findEmpresaIdByUsuarioId(usuarioActualService.obtenerUsuarioId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Empresa no encontrada"));
        empresaRepository.findByIdForUpdate(empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Empresa no encontrada"));

        Usuario actor = usuarioActualService.obtenerUsuario();
        if (!Boolean.TRUE.equals(actor.getEstado()) || !Boolean.TRUE.equals(actor.getSucursal().getEstado())
                || actor.getRol().getModulos().stream().noneMatch(modulo -> autoridad.equals(modulo.getCodigo()))) {
            throw new AccessDeniedException("No tienes la autoridad " + autoridad);
        }
        return actor;
    }

    public void validarDelegacion(Rol rolActor, Collection<Modulo> modulosDestino) {
        if (!ids(rolActor.getModulos()).containsAll(ids(modulosDestino))) {
            throw new AccessDeniedException("No puedes gestionar módulos fuera de tus propias autoridades");
        }
    }

    public Set<UUID> obtenerCatalogo() {
        return ids(moduloRepository.findAll());
    }

    public boolean esAdministradorEfectivo(Usuario usuario, Set<UUID> catalogo) {
        return Boolean.TRUE.equals(usuario.getEstado()) && Boolean.TRUE.equals(usuario.getSucursal().getEstado())
                && tieneTodosLosModulos(usuario.getRol().getModulos(), catalogo);
    }

    public boolean tieneTodosLosModulos(Collection<Modulo> modulos, Set<UUID> catalogo) {
        return !catalogo.isEmpty() && ids(modulos).containsAll(catalogo);
    }

    public boolean existeAdministradorEfectivo(UUID empresaId, Set<UUID> catalogo) {
        return !catalogo.isEmpty() && usuarioRepository.findRolesActivosDeEmpresa(empresaId).stream()
                .anyMatch(rol -> tieneTodosLosModulos(rol.getModulos(), catalogo));
    }

    public void validarAdministradorRestante(UUID empresaId, Set<UUID> catalogo) {
        if (!existeAdministradorEfectivo(empresaId, catalogo)) {
            throw new ReglaNegocioException("La empresa debe conservar al menos un administrador efectivo activo");
        }
    }

    private Set<UUID> ids(Collection<Modulo> modulos) {
        return modulos.stream().map(Modulo::getId).collect(Collectors.toSet());
    }
}
