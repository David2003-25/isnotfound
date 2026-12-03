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
    private final com.bastard.isnotfound.service.seguridad.UsuarioActualService usuarioActualService;
    private final AuditoriaService auditoriaService;

    @Transactional
    public AlmacenResponse registrarAlmacen(CrearAlmacenRequest request) {
        if (request.sucursalId() != null) usuarioActualService.validarSucursal(request.sucursalId());

        String codigo = request.codigo().trim().toUpperCase();

        Sucursal sucursal = sucursalRepository
                .findByIdForUpdate(usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Sucursal no encontrada con ID: " + request.sucursalId()));

        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException(
                    "No se puede registrar un almacén en una sucursal inactiva");
        }

        if (almacenRepository.existsBySucursalIdAndCodigo(
                usuarioActualService.obtenerSucursalId(), codigo)) {

            throw new RecursoDuplicadoException(
                    "Ya existe un almacén con el código: " + codigo + " en esta sucursal");
        }

        Usuario responsable = null;

        if (request.responsableId() != null) {
            responsable = obtenerResponsableActivo(request.responsableId());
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

        Almacen guardado = almacenRepository.save(almacen);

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

        Almacen almacen = almacenRepository
                .findByIdForUpdate(request.id()).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException(
                        "Almacén no encontrado con ID: " + request.id()));

        if (request.responsableId() != null) {
            almacen.setResponsable(
                    obtenerResponsableActivo(request.responsableId()));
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

        Almacen guardado = almacenRepository.save(almacen);

        auditoriaService.registrarEvento(
                "EMPRESA",
                "ACTUALIZAR",
                "Almacen",
                guardado.getId().toString(),
                "Almacén actualizado: " + guardado.getCodigo()
        );

        return convertirAlmacenAResponse(guardado);
    }

    @Transactional
    public void desactivarAlmacen(UUID id) {

        Almacen almacen = almacenRepository.findByIdForUpdate(id).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException(
                        "Almacén no encontrado con ID: " + id));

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

        Almacen referencia = almacenRepository.findById(id).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException(
                        "Almacén no encontrado con ID: " + id));

        Sucursal sucursal = sucursalRepository
                .findByIdForUpdate(referencia.getSucursal().getId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Sucursal del almacén no encontrada"));

        Almacen almacen = almacenRepository.findByIdForUpdate(id).filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).orElseThrow(() -> new RecursoNoEncontradoException(
                        "Almacén no encontrado con ID: " + id));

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
                almacenRepository.findByEstado(estado).stream().filter(local -> usuarioActualService.pertenece(local.getSucursal().getId())).toList());
    }

    @Transactional(readOnly = true)
    public List<AlmacenResponse> listarTodos() {

        return convertirListAResponse(
                almacenRepository.findBySucursalId(usuarioActualService.obtenerSucursalId()));
    }

    private Usuario obtenerResponsableActivo(UUID id) {

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Usuario responsable no encontrado con ID: " + id));

        if (!Boolean.TRUE.equals(usuario.getEstado())) {
            throw new ReglaNegocioException(
                    "El usuario responsable se encuentra inactivo");
        }

        usuarioActualService.validarSucursal(usuario.getSucursal().getId());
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