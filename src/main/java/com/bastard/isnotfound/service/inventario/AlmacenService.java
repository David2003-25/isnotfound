package com.bastard.isnotfound.service.inventario;

import com.bastard.isnotfound.dto.inventario.request.ActualizarAlmacenRequest;
import com.bastard.isnotfound.dto.inventario.request.CrearAlmacenRequest;
import com.bastard.isnotfound.dto.inventario.response.AlmacenResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.inventario.Almacen;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.inventario.ProductoAlmacenRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.comun.IdentificadoresComerciales;

import com.bastard.isnotfound.service.seguridad.PoliticaPrivilegiosService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AlmacenService {

    private final AlmacenRepository almacenRepository;
    private final SucursalRepository sucursalRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoAlmacenRepository productoAlmacenRepository;
    private final UsuarioActualService usuarioActualService;
    private final AuditoriaService auditoriaService;
    private final PoliticaPrivilegiosService privilegios;

    @Transactional
    public AlmacenResponse registrarAlmacen(CrearAlmacenRequest request) {
        Usuario actor = privilegios.bloquearEmpresa("EMPRESA");
        UUID sucursalId = request.sucursalId() != null ? request.sucursalId() : actor.getSucursal().getId();
        Sucursal sucursal = bloquearSucursal(sucursalId, actor.getSucursal().getEmpresa().getId());
        String codigo = IdentificadoresComerciales.normalizarCodigo(request.codigo());

        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException(
                    "No se puede registrar un almacén en una sucursal inactiva");
        }

        if (almacenRepository.existsBySucursalIdAndCodigo(sucursalId, codigo)) {

            throw new RecursoDuplicadoException(mensajeCodigoDuplicado(codigo));
        }

        Usuario responsable = null;

        if (request.responsableId() != null) {
            responsable = obtenerResponsableActivo(request.responsableId(), sucursalId);
        }

        Almacen almacen = new Almacen();

        almacen.setSucursal(sucursal);
        almacen.setResponsable(responsable);
        almacen.setCodigo(codigo);
        almacen.setUbicacion(request.ubicacion());
        almacen.setUbigeo(request.ubigeo());
        almacen.setDepartamento(request.departamento());
        almacen.setProvincia(request.provincia());
        almacen.setDistrito(request.distrito());
        almacen.setEstado(true);

        Almacen guardado = IdentificadoresComerciales.guardar(
                () -> almacenRepository.saveAndFlush(almacen), mensajeCodigoDuplicado(codigo));

        auditoriaService.registrarEvento(
                "EMPRESA",
                "REGISTRAR",
                "Almacen",
                guardado.getId().toString(),
                "Almacén registrado: " + guardado.getCodigo()
        );

        return convertirAlmacenAResponse(guardado);
    }

    @Transactional
    public AlmacenResponse actualizarAlmacen(ActualizarAlmacenRequest request) {
        privilegios.bloquearEmpresa("EMPRESA");
        Almacen almacen = bloquearAlmacenAdministrativo(request.id());
        String codigoAnterior = almacen.getCodigo();
        if (request.codigo() != null) {
            String codigo = IdentificadoresComerciales.normalizarCodigo(request.codigo());
            if (!codigo.equals(codigoAnterior) && almacenRepository.existsBySucursalIdAndCodigoAndIdNot(
                    almacen.getSucursal().getId(), codigo, almacen.getId())) {
                throw new RecursoDuplicadoException(mensajeCodigoDuplicado(codigo));
            }
            almacen.setCodigo(codigo);
        }

        if (request.responsableId() != null) {
            almacen.setResponsable(
                    obtenerResponsableActivo(request.responsableId(), almacen.getSucursal().getId()));
        }

        if (request.ubicacion() != null) {
            almacen.setUbicacion(request.ubicacion());
        }

        if (request.ubigeo() != null) {
            almacen.setUbigeo(request.ubigeo());
        }

        if (request.departamento() != null) {
            almacen.setDepartamento(request.departamento());
        }

        if (request.provincia() != null) {
            almacen.setProvincia(request.provincia());
        }

        if (request.distrito() != null) {
            almacen.setDistrito(request.distrito());
        }

        Almacen guardado = IdentificadoresComerciales.guardar(
                () -> almacenRepository.saveAndFlush(almacen), mensajeCodigoDuplicado(almacen.getCodigo()));

        auditoriaService.registrarEvento(
                "EMPRESA",
                "ACTUALIZAR",
                "Almacen",
                guardado.getId().toString(),
                "Almacén actualizado: " + guardado.getCodigo()
                        + IdentificadoresComerciales.detalleCambio("código", codigoAnterior, guardado.getCodigo())
        );

        return convertirAlmacenAResponse(guardado);
    }

    @Transactional
    public void desactivarAlmacen(UUID id) {
        privilegios.bloquearEmpresa("EMPRESA");
        Almacen almacen = bloquearAlmacenAdministrativo(id);

        if (!Boolean.TRUE.equals(almacen.getEstado())) {
            return;
        }

        if (productoAlmacenRepository.existsStockPositivoByAlmacenId(id)) {
            throw new ReglaNegocioException(
                    "No se puede desactivar el almacén porque posee stock físico o en revisión");
        }

        almacen.setEstado(false);
        almacenRepository.save(almacen);

        auditoriaService.registrarEvento(
                "EMPRESA",
                "DESACTIVAR",
                "Almacen",
                id.toString(),
                "Almacén desactivado: " + almacen.getCodigo()
        );
    }

    @Transactional
    public void reactivarAlmacen(UUID id) {
        privilegios.bloquearEmpresa("EMPRESA");
        UUID empresaId = usuarioActualService.obtenerEmpresaId();
        UUID sucursalId = almacenRepository.findSucursalIdByAlmacenIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Almacén no encontrado con ID: " + id));
        Sucursal sucursal = bloquearSucursal(sucursalId, empresaId);
        Almacen almacen = bloquearAlmacenAdministrativo(id);

        if (Boolean.TRUE.equals(almacen.getEstado())) {
            return;
        }

        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException(
                    "No se puede reactivar el almacén porque su sucursal está inactiva");
        }

        almacen.setEstado(true);
        almacenRepository.save(almacen);

        auditoriaService.registrarEvento(
                "EMPRESA",
                "REACTIVAR",
                "Almacen",
                id.toString(),
                "Almacén reactivado: " + almacen.getCodigo()
        );
    }

    @Transactional(readOnly = true)
    public AlmacenResponse obtenerPorId(UUID id) {

        Almacen almacen = almacenRepository.findById(id).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException(
                        "Almacén no encontrado con ID: " + id));

        return convertirAlmacenAResponse(almacen);
    }

    @Transactional(readOnly = true)
    public List<AlmacenResponse> listarPorSucursal(UUID sucursalId) {
        usuarioActualService.validarSucursal(sucursalId);

        return convertirListAResponse(
                almacenRepository.findBySucursalId(sucursalId));
    }

    @Transactional(readOnly = true)
    public List<AlmacenResponse> listarPorEstado(Boolean estado) {

        return convertirListAResponse(
                almacenRepository.findBySucursalIdAndEstado(usuarioActualService.obtenerSucursalId(), estado));
    }

    @Transactional(readOnly = true)
    public List<AlmacenResponse> listarTodos() {

        return convertirListAResponse(
                almacenRepository.findBySucursalId(usuarioActualService.obtenerSucursalId()));
    }

    @Transactional(readOnly = true)
    public List<AlmacenResponse> listarAdministrativos(UUID sucursalId, Boolean estado) {
        List<Almacen> almacenes;
        if (sucursalId == null) {
            almacenes = almacenRepository.findBySucursalEmpresaId(usuarioActualService.obtenerEmpresaId());
        } else {
            usuarioActualService.validarSucursalDeEmpresa(sucursalId);
            almacenes = almacenRepository.findBySucursalId(sucursalId);
        }
        return almacenes.stream()
                .filter(almacen -> estado == null || estado.equals(almacen.getEstado()))
                .map(this::convertirAlmacenAResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AlmacenResponse obtenerAdministrativo(UUID id) {
        return almacenRepository.findByIdAndSucursalEmpresaId(id, usuarioActualService.obtenerEmpresaId())
                .map(this::convertirAlmacenAResponse)
                .orElseThrow(() -> new RecursoNoEncontradoException("Almacén no encontrado con ID: " + id));
    }

    private Almacen bloquearAlmacenAdministrativo(UUID id) {
        return almacenRepository.findByIdAndSucursalEmpresaIdForUpdate(id, usuarioActualService.obtenerEmpresaId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Almacén no encontrado con ID: " + id));
    }

    private Sucursal bloquearSucursal(UUID sucursalId, UUID empresaId) {
        return sucursalRepository.findByIdAndEmpresaIdForUpdate(sucursalId, empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada con ID: " + sucursalId));
    }

    private String mensajeCodigoDuplicado(String codigo) {
        return "Ya existe un almacén con el código: " + codigo + " en esta sucursal";
    }

    private Usuario obtenerResponsableActivo(UUID id, UUID sucursalId) {
        Usuario usuario = usuarioRepository.findByIdAndSucursalId(id, sucursalId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Usuario responsable no encontrado con ID: " + id));

        if (!Boolean.TRUE.equals(usuario.getEstado())) {
            throw new ReglaNegocioException(
                    "El usuario responsable se encuentra inactivo");
        }

        return usuario;
    }

    public AlmacenResponse convertirAlmacenAResponse(Almacen almacen) {

        String responsableNombre = null;
        UUID responsableId = null;

        if (almacen.getResponsable() != null) {

            responsableId = almacen.getResponsable().getId();

            responsableNombre =
                    almacen.getResponsable().getNombre() + " " +
                    almacen.getResponsable().getApellido();
        }

        return new AlmacenResponse(
                almacen.getId(),
                almacen.getSucursal().getId(),
                almacen.getSucursal().getNombre(),
                responsableId,
                responsableNombre,
                almacen.getCodigo(),
                almacen.getUbicacion(),
                almacen.getUbigeo(),
                almacen.getDepartamento(),
                almacen.getProvincia(),
                almacen.getDistrito(),
                almacen.getEstado()
        );
    }

    public List<AlmacenResponse> convertirListAResponse(
            List<Almacen> almacenes) {

        List<AlmacenResponse> responses = new ArrayList<>();

        for (Almacen almacen : almacenes) {
            responses.add(convertirAlmacenAResponse(almacen));
        }

        return responses;
    }
}
