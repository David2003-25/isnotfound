package com.bastard.isnotfound.service.empresa;

import com.bastard.isnotfound.dto.empresa.request.ActualizarSucursalRequest;
import com.bastard.isnotfound.dto.empresa.request.CrearSucursalRequest;
import com.bastard.isnotfound.dto.empresa.response.SucursalResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.empresa.Empresa;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SucursalService {

    private final SucursalRepository sucursalRepository;
    private final EmpresaRepository empresaRepository;
    private final AlmacenRepository almacenRepository;
    private final SerieRepository serieRepository;
    private final UsuarioRepository usuarioRepository;
    private final com.bastard.isnotfound.service.seguridad.UsuarioActualService usuarioActualService;
    private final AuditoriaService auditoriaService;

    @Transactional
    public SucursalResponse registrarSucursal(CrearSucursalRequest request) {
        if (!Boolean.TRUE.equals(usuarioActualService.obtenerUsuario().getRol().getEsAdministrador())) throw new org.springframework.security.access.AccessDeniedException("Solo un administrador puede crear sucursales");
        if (sucursalRepository.existsByEmpresaIdAndCodigoEstablecimiento(request.empresaId(),
                request.codigoEstablecimiento())) {
            throw new RecursoDuplicadoException(
                    "Ya existe una sucursal con el código de establecimiento: " + request.codigoEstablecimiento());
        }

        Empresa empresa = empresaRepository.findById(request.empresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró la empresa con ID: " + request.empresaId()));

        Sucursal sucursal = new Sucursal();
        sucursal.setEmpresa(empresa);
        sucursal.setCodigoEstablecimiento(request.codigoEstablecimiento());
        sucursal.setNombre(request.nombre());
        sucursal.setDireccion(request.direccion());
        sucursal.setUbigeo(request.ubigeo());
        sucursal.setDepartamento(request.departamento());
        sucursal.setProvincia(request.provincia());
        sucursal.setDistrito(request.distrito());
        sucursal.setTelefono(request.telefono());
        sucursal.setEmail(request.email() != null ? request.email().toLowerCase().trim() : null);
        sucursal.setEstado(true);

        Sucursal guardada = sucursalRepository.save(sucursal);

        auditoriaService.registrarEvento(
                "EMPRESA",
                "REGISTRAR",
                "Sucursal",
                guardada.getId().toString(),
                "Sucursal registrada: " + guardada.getCodigoEstablecimiento());

        return convertirSucursalAResponse(guardada);
    }

    @Transactional
    public SucursalResponse actualizarSucursal(ActualizarSucursalRequest request) {
        usuarioActualService.validarSucursal(request.id());
        Sucursal sucursal = sucursalRepository.findByIdForUpdate(request.id())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Sucursal no encontrada con ID: " + request.id()));

        if (request.nombre() != null && !request.nombre().isBlank()) {
            sucursal.setNombre(request.nombre());
        }
        if (request.direccion() != null) {
            sucursal.setDireccion(request.direccion());
        }
        if (request.ubigeo() != null) {
            sucursal.setUbigeo(request.ubigeo());
        }
        if (request.departamento() != null) {
            sucursal.setDepartamento(request.departamento());
        }
        if (request.provincia() != null) {
            sucursal.setProvincia(request.provincia());
        }
        if (request.distrito() != null) {
            sucursal.setDistrito(request.distrito());
        }
        if (request.telefono() != null) {
            sucursal.setTelefono(request.telefono());
        }
        if (request.email() != null && !request.email().isBlank()) {
            sucursal.setEmail(request.email().toLowerCase().trim());
        }

        Sucursal guardada = sucursalRepository.save(sucursal);

        auditoriaService.registrarEvento(
                "EMPRESA",
                "ACTUALIZAR",
                "Sucursal",
                guardada.getId().toString(),
                "Sucursal actualizada: " + guardada.getCodigoEstablecimiento());

        return convertirSucursalAResponse(guardada);
    }

    @Transactional
    public void desactivarSucursal(UUID id) {
        usuarioActualService.validarSucursal(id);
        Sucursal sucursal = sucursalRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada con ID: " + id));

        long usuariosActivos = usuarioRepository.countBySucursalIdAndEstadoTrue(id);
        if (usuariosActivos > 0) {
            throw new ReglaNegocioException(
                    "No se puede desactivar la sucursal porque tiene " + usuariosActivos + " usuario(s) activo(s)");
        }

        // RN015: No se podrá desactivar una sucursal que tenga almacenes activos o
        // series en uso
        long almacenesActivos = almacenRepository.countBySucursalIdAndEstadoTrue(id);
        if (almacenesActivos > 0) {
            throw new ReglaNegocioException(
                    "No se puede desactivar la sucursal porque tiene " + almacenesActivos + " almacén(es) activo(s)");
        }

        long seriesActivas = serieRepository.countBySucursalIdAndEstadoTrue(id);
        if (seriesActivas > 0) {
            throw new ReglaNegocioException("No se puede desactivar la sucursal porque tiene " + seriesActivas
                    + " serie(s) de comprobantes activa(s)");
        }

        sucursal.setEstado(false);
        sucursalRepository.save(sucursal);
        auditoriaService.registrarEvento("EMPRESA", "DESACTIVAR", "Sucursal", id.toString(),
                "Sucursal desactivada: " + sucursal.getCodigoEstablecimiento());
    }

    @Transactional
    public void reactivarSucursal(UUID id) {
        usuarioActualService.validarSucursal(id);

        Sucursal sucursal = sucursalRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Sucursal no encontrada con ID: " + id));

        if (Boolean.TRUE.equals(sucursal.getEstado())) {
            return;
        }

        sucursal.setEstado(true);
        sucursalRepository.save(sucursal);

        auditoriaService.registrarEvento(
                "EMPRESA",
                "REACTIVAR",
                "Sucursal",
                id.toString(),
                "Sucursal reactivada: " + sucursal.getCodigoEstablecimiento());
    }

    @Transactional(readOnly = true)
    public SucursalResponse obtenerPorId(UUID id) {
        usuarioActualService.validarSucursal(id);
        Sucursal sucursal = sucursalRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada con ID: " + id));
        return convertirSucursalAResponse(sucursal);
    }

    @Transactional(readOnly = true)
    public List<SucursalResponse> listarPorEmpresa(UUID empresaId) {
        return convertirListAResponse(sucursalRepository.findByEmpresaId(empresaId));
    }

    @Transactional(readOnly = true)
    public List<SucursalResponse> listarPorEstado(Boolean estado) {
        return convertirListAResponse(sucursalRepository.findByEstado(estado));
    }

    @Transactional(readOnly = true)
    public List<SucursalResponse> listarTodas() {
        return List.of(convertirSucursalAResponse(usuarioActualService.obtenerSucursal()));
    }

    public SucursalResponse convertirSucursalAResponse(Sucursal sucursal) {
        return new SucursalResponse(
                sucursal.getId(),
                sucursal.getEmpresa().getId(),
                sucursal.getEmpresa().getRazonSocial(),
                sucursal.getCodigoEstablecimiento(),
                sucursal.getNombre(),
                sucursal.getDireccion(),
                sucursal.getUbigeo(),
                sucursal.getDepartamento(),
                sucursal.getProvincia(),
                sucursal.getDistrito(),
                sucursal.getTelefono(),
                sucursal.getEmail(),
                sucursal.getEstado());
    }

    public List<SucursalResponse> convertirListAResponse(List<Sucursal> sucursales) {
        List<SucursalResponse> responses = new ArrayList<>();
        for (Sucursal sucursal : sucursales) {
            if (!usuarioActualService.pertenece(sucursal.getId())) continue;
            responses.add(convertirSucursalAResponse(sucursal));
        }
        return responses;
    }
}
