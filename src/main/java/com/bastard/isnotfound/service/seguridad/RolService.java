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
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RolService {

    private final RolRepository rolRepository;
    private final ModuloRepository moduloRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final PoliticaPrivilegiosService privilegios;

    @Transactional(readOnly = true)
    public List<RolDetalleResponse> listarTodos() {
        return rolRepository.findAllConModulos().stream()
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
        Usuario actor = privilegios.bloquearEmpresa("USUARIOS");
        String nombre = request.nombre().trim().toUpperCase(Locale.ROOT);
        if (rolRepository.existsByNombre(nombre)) {
            throw new RecursoDuplicadoException("Ya existe un rol con el nombre: " + nombre);
        }

        Set<Modulo> modulos = cargarModulos(request.modulosIds());
        privilegios.validarDelegacion(actor.getRol(), modulos);

        Rol rol = new Rol();
        rol.setNombre(nombre);
        rol.setModulos(modulos);
        Rol guardado = rolRepository.save(rol);

        auditoriaService.registrarEvento("USUARIOS", "CREAR", "Rol", guardado.getId().toString(),
                "Rol creado: " + guardado.getNombre());

        return new RolDetalleResponse(guardado.getId(), guardado.getNombre(), Set.copyOf(guardado.getModulos()));
    }

    @Transactional
    public RolDetalleResponse actualizarRol(ActualizarRolRequest request) {
        Usuario actor = privilegios.bloquearEmpresa("USUARIOS");
        UUID empresaId = actor.getSucursal().getEmpresa().getId();
        Rol rol = rolRepository.findByIdForUpdate(request.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Rol no encontrado con ID: " + request.id()));
        privilegios.validarDelegacion(actor.getRol(), rol.getModulos());

        String nombre = request.nombre().trim().toUpperCase(Locale.ROOT);
        if (!rol.getNombre().equalsIgnoreCase(nombre) && rolRepository.existsByNombre(nombre)) {
            throw new RecursoDuplicadoException("Ya existe otro rol con el nombre: " + nombre);
        }

        Set<Modulo> modulos = cargarModulos(request.modulosIds());
        privilegios.validarDelegacion(actor.getRol(), modulos);
        Set<UUID> catalogo = privilegios.obtenerCatalogo();
        boolean pierdeAdministradores = privilegios.tieneTodosLosModulos(rol.getModulos(), catalogo)
                && !privilegios.tieneTodosLosModulos(modulos, catalogo)
                && usuarioRepository.existsByRolIdAndSucursalEmpresaIdAndSucursalEstadoTrueAndEstadoTrue(rol.getId(), empresaId);

        rol.setNombre(nombre);
        rol.setModulos(modulos);
        Rol guardado = rolRepository.save(rol);
        if (pierdeAdministradores) {
            rolRepository.flush();
            privilegios.validarAdministradorRestante(empresaId, catalogo);
        }

        auditoriaService.registrarEvento("USUARIOS", "ACTUALIZAR", "Rol", guardado.getId().toString(),
                "Rol actualizado: " + guardado.getNombre());

        return new RolDetalleResponse(guardado.getId(), guardado.getNombre(), Set.copyOf(guardado.getModulos()));
    }

    private Set<Modulo> cargarModulos(Collection<UUID> ids) {
        Set<Modulo> modulos = new HashSet<>(moduloRepository.findAllById(ids));
        if (modulos.size() != ids.size()) {
            throw new ReglaNegocioException("La lista contiene módulos inexistentes o repetidos");
        }
        return modulos;
    }
}
