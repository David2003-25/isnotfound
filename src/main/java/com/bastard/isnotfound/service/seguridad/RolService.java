package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.dto.seguridad.request.ActualizarRolRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearRolRequest;
import com.bastard.isnotfound.dto.seguridad.response.RolDetalleResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.repository.seguridad.RolRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RolService {

    private final RolRepository rolRepository;
    private final ModuloRepository moduloRepository;
    private final com.bastard.isnotfound.repository.seguridad.UsuarioRepository usuarioRepository;
    private final UsuarioActualService usuarioActualService;
    private final AuditoriaService auditoriaService;

    @Transactional(readOnly = true)
    public List<RolDetalleResponse> listarTodos() {
        return rolRepository.findAll().stream()
                .map(r -> new RolDetalleResponse(r.getId(), r.getNombre(), Set.copyOf(r.getModulos())))
                .toList();
    }

    @Transactional(readOnly = true)
    public RolDetalleResponse obtenerPorId(UUID id) {
        Rol rol = rolRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Rol no encontrado con ID: " + id));
        return new RolDetalleResponse(rol.getId(), rol.getNombre(), Set.copyOf(rol.getModulos()));
    }

    @Transactional
    public RolDetalleResponse crearRol(CrearRolRequest request) {
        String nombre = request.nombre().trim().toUpperCase();
        if (rolRepository.existsByNombre(nombre)) {
            throw new RecursoDuplicadoException("Ya existe un rol con el nombre: " + nombre);
        }

        Set<Modulo> modulos = new HashSet<>(moduloRepository.findAllById(request.modulosIds()));
        if (modulos.size() != request.modulosIds().size()) {
            throw new ReglaNegocioException("Uno o más módulos especificados no existen");
        }

        Usuario actor = usuarioActualService.obtenerUsuario();
        validarPrivilegiosModulos(actor, modulos);

        Rol rol = new Rol();
        rol.setNombre(nombre);
        rol.setEsAdministrador(false);
        rol.setModulos(modulos);
        Rol guardado = rolRepository.save(rol);

        auditoriaService.registrarEvento("USUARIOS", "CREAR", "Rol", guardado.getId().toString(),
                "Rol creado: " + guardado.getNombre());

        return new RolDetalleResponse(guardado.getId(), guardado.getNombre(), Set.copyOf(guardado.getModulos()));
    }

    @Transactional
    public RolDetalleResponse actualizarRol(ActualizarRolRequest request) {
        if (!Boolean.TRUE.equals(usuarioActualService.obtenerUsuario().getRol().getEsAdministrador())) throw new AccessDeniedException("La edición de roles compartidos requiere administrador");
        Rol rol = rolRepository.findByIdForUpdate(request.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Rol no encontrado con ID: " + request.id()));

        Usuario actor = usuarioActualService.obtenerUsuario();
        boolean actorEsAdmin = Boolean.TRUE.equals(actor.getRol().getEsAdministrador());
        if (usuarioRepository.existsByRolIdAndSucursalIdNot(rol.getId(), actor.getSucursal().getId())) throw new AccessDeniedException("El rol se usa en otra sucursal; no se puede editar localmente");

        if (!actorEsAdmin && rol.getId().equals(actor.getRol().getId())) {
            throw new AccessDeniedException("No puedes modificar tu propio rol");
        }
        if (Boolean.TRUE.equals(rol.getEsAdministrador()) && !actorEsAdmin) {
            throw new AccessDeniedException("Solo un administrador puede modificar el rol administrador");
        }

        String nombre = request.nombre().trim().toUpperCase();
        if (!rol.getNombre().equalsIgnoreCase(nombre) && rolRepository.existsByNombre(nombre)) {
            throw new RecursoDuplicadoException("Ya existe otro rol con el nombre: " + nombre);
        }

        Set<Modulo> modulos = new HashSet<>(moduloRepository.findAllById(request.modulosIds()));
        if (modulos.size() != request.modulosIds().size()) {
            throw new ReglaNegocioException("Uno o más módulos especificados no existen");
        }

        validarPrivilegiosModulos(actor, modulos);

        if (Boolean.TRUE.equals(rol.getEsAdministrador())) {
            Set<String> codigos = modulos.stream().map(Modulo::getCodigo).collect(Collectors.toSet());
            if (!codigos.contains("USUARIOS") || !codigos.contains("EMPRESA")) {
                throw new ReglaNegocioException("El rol administrador debe conservar al menos USUARIOS y EMPRESA");
            }
        }

        rol.setNombre(nombre);
        rol.setModulos(modulos);
        Rol guardado = rolRepository.save(rol);

        auditoriaService.registrarEvento("USUARIOS", "ACTUALIZAR", "Rol", guardado.getId().toString(),
                "Rol actualizado: " + guardado.getNombre());

        return new RolDetalleResponse(guardado.getId(), guardado.getNombre(), Set.copyOf(guardado.getModulos()));
    }

    private void validarPrivilegiosModulos(Usuario actor, Set<Modulo> modulosSolicitados) {
        if (Boolean.TRUE.equals(actor.getRol().getEsAdministrador())) {
            return;
        }
        Set<UUID> modulosActor = actor.getRol().getModulos().stream()
                .map(Modulo::getId)
                .collect(Collectors.toSet());
        for (Modulo m : modulosSolicitados) {
            if (!modulosActor.contains(m.getId())) {
                throw new AccessDeniedException("No puedes otorgar módulos fuera de tus propias autoridades: " + m.getCodigo());
            }
        }
    }
}
