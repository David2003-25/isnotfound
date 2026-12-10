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
import com.bastard.isnotfound.service.comun.IdentificadoresComerciales;
import com.bastard.isnotfound.service.seguridad.PoliticaPrivilegiosService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SucursalService {

    private final SucursalRepository sucursalRepository;
    private final EmpresaRepository empresaRepository;
    private final AlmacenRepository almacenRepository;
    private final SerieRepository serieRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioActualService usuarioActualService;
    private final AuditoriaService auditoriaService;
    private final PoliticaPrivilegiosService privilegios;

    @Transactional
    public SucursalResponse registrarSucursal(CrearSucursalRequest request) {
        privilegios.bloquearEmpresa("EMPRESA");
        usuarioActualService.validarEmpresa(request.empresaId());
        if (sucursalRepository.existsByEmpresaIdAndCodigoEstablecimiento(request.empresaId(),
                request.codigoEstablecimiento())) {
            throw new RecursoDuplicadoException(mensajeCodigoDuplicado(request.codigoEstablecimiento()));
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

        Sucursal guardada = IdentificadoresComerciales.guardar(
                () -> sucursalRepository.saveAndFlush(sucursal), mensajeCodigoDuplicado(request.codigoEstablecimiento()));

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
        Sucursal sucursal = bloquearSucursalAdministrativa(request.id());
        String codigoAnterior = sucursal.getCodigoEstablecimiento();
        String codigo = request.codigoEstablecimiento();
        if (codigo != null) {
            IdentificadoresComerciales.validarLongitud(codigo, 12, "El código de establecimiento");
            if (!codigo.equals(codigoAnterior) && sucursalRepository.existsByEmpresaIdAndCodigoEstablecimientoAndIdNot(
                    sucursal.getEmpresa().getId(), codigo, sucursal.getId())) {
                throw new RecursoDuplicadoException(mensajeCodigoDuplicado(codigo));
            }
            sucursal.setCodigoEstablecimiento(codigo);
        }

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

        Sucursal guardada = IdentificadoresComerciales.guardar(
                () -> sucursalRepository.saveAndFlush(sucursal), mensajeCodigoDuplicado(sucursal.getCodigoEstablecimiento()));

        auditoriaService.registrarEvento(
                "EMPRESA",
                "ACTUALIZAR",
                "Sucursal",
                guardada.getId().toString(),
                "Sucursal actualizada: " + guardada.getCodigoEstablecimiento()
                        + IdentificadoresComerciales.detalleCambio("código de establecimiento", codigoAnterior, guardada.getCodigoEstablecimiento()));

        return convertirSucursalAResponse(guardada);
    }

    @Transactional
    public void desactivarSucursal(UUID id) {
        Sucursal sucursal = bloquearSucursalAdministrativa(id);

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
        Sucursal sucursal = bloquearSucursalAdministrativa(id);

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
        return convertirSucursalAResponse(usuarioActualService.validarSucursalDeEmpresa(id));
    }

    @Transactional(readOnly = true)
    public List<SucursalResponse> listarPorEmpresa(UUID empresaId) {
        usuarioActualService.validarEmpresa(empresaId);
        return convertirListAResponse(sucursalRepository.findByEmpresaId(empresaId));
    }

    @Transactional(readOnly = true)
    public List<SucursalResponse> listarPorEstado(Boolean estado) {
        if (usuarioActualService.tieneAutoridad("EMPRESA") || usuarioActualService.tieneAutoridad("USUARIOS")) {
            return convertirListAResponse(sucursalRepository.findByEmpresaIdAndEstado(usuarioActualService.obtenerEmpresaId(), estado));
        }
        Sucursal sucursal = usuarioActualService.obtenerSucursal();
        return Objects.equals(estado, sucursal.getEstado()) ? List.of(convertirSucursalAResponse(sucursal)) : List.of();
    }

    @Transactional(readOnly = true)
    public List<SucursalResponse> listarTodas() {
        return convertirListAResponse(sucursalRepository.findByEmpresaId(usuarioActualService.obtenerEmpresaId()));
    }

    private Sucursal bloquearSucursalAdministrativa(UUID id) {
        privilegios.bloquearEmpresa("EMPRESA");
        return sucursalRepository.findByIdAndEmpresaIdForUpdate(id, usuarioActualService.obtenerEmpresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada con ID: " + id));
    }

    private String mensajeCodigoDuplicado(String codigo) {
        return "Ya existe una sucursal con el código de establecimiento: " + codigo;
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
        return sucursales.stream().map(this::convertirSucursalAResponse).toList();
    }
}
