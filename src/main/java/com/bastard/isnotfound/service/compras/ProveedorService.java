package com.bastard.isnotfound.service.compras;

import com.bastard.isnotfound.dto.proveedor.request.ActualizarProveedorRequest;
import com.bastard.isnotfound.dto.proveedor.request.CrearProveedorRequest;
import com.bastard.isnotfound.dto.proveedor.response.ProveedorResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.model.compras.Proveedor;
import com.bastard.isnotfound.repository.compras.ProveedorRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProveedorService {

    private final ProveedorRepository proveedorRepository;
    private final AuditoriaService auditoriaService;

    @Transactional
    public ProveedorResponse registrarProveedor(
            CrearProveedorRequest request) {

        String tipoDoc = request.tipoDocumento().trim();
        String numDoc = request.numeroDocumento().trim();

        if (proveedorRepository.existsByTipoDocumentoAndNumeroDocumento(
                tipoDoc, numDoc)) {

            throw new RecursoDuplicadoException(
                    "Ya existe un proveedor con el documento: "
                            + tipoDoc + " - " + numDoc);
        }

        Proveedor proveedor = new Proveedor();

        proveedor.setTipoDocumento(tipoDoc);
        proveedor.setNumeroDocumento(numDoc);
        proveedor.setRazonSocial(request.razonSocial().trim());
        proveedor.setNombreComercial(request.nombreComercial());
        proveedor.setCorreoElectronico(request.correoElectronico());
        proveedor.setTelefono(request.telefono());
        proveedor.setPais(request.pais());
        proveedor.setDireccion(request.direccion());
        proveedor.setContacto(request.contacto());
        proveedor.setEstado(true);

        Proveedor guardado = proveedorRepository.save(proveedor);

        auditoriaService.registrarEvento(
                "COMPRAS",
                "REGISTRAR",
                "Proveedor",
                guardado.getId().toString(),
                "Proveedor registrado: " + guardado.getRazonSocial()
        );

        return convertirProveedorAResponse(guardado);
    }

    @Transactional
    public ProveedorResponse actualizarProveedor(
            ActualizarProveedorRequest request) {

        Proveedor proveedor = proveedorRepository.findById(request.id())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Proveedor no encontrado con ID: " + request.id()));

        if (request.razonSocial() != null &&
                !request.razonSocial().isBlank()) {

            proveedor.setRazonSocial(request.razonSocial().trim());
        }

        if (request.nombreComercial() != null) {
            proveedor.setNombreComercial(request.nombreComercial());
        }

        if (request.correoElectronico() != null) {
            proveedor.setCorreoElectronico(request.correoElectronico());
        }

        if (request.telefono() != null) {
            proveedor.setTelefono(request.telefono());
        }

        if (request.pais() != null) {
            proveedor.setPais(request.pais());
        }

        if (request.direccion() != null) {
            proveedor.setDireccion(request.direccion());
        }

        if (request.contacto() != null) {
            proveedor.setContacto(request.contacto());
        }

        Proveedor guardado = proveedorRepository.save(proveedor);

        auditoriaService.registrarEvento(
                "COMPRAS",
                "ACTUALIZAR",
                "Proveedor",
                guardado.getId().toString(),
                "Proveedor actualizado: " + guardado.getRazonSocial()
        );

        return convertirProveedorAResponse(guardado);
    }

    @Transactional
    public void desactivarProveedor(UUID id) {

        Proveedor proveedor = proveedorRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Proveedor no encontrado con ID: " + id));

        if (!Boolean.TRUE.equals(proveedor.getEstado())) {
            return;
        }

        proveedor.setEstado(false);
        proveedorRepository.save(proveedor);

        auditoriaService.registrarEvento(
                "COMPRAS",
                "DESACTIVAR",
                "Proveedor",
                id.toString(),
                "Proveedor desactivado: " + proveedor.getRazonSocial()
        );
    }

    @Transactional
    public void reactivarProveedor(UUID id) {

        Proveedor proveedor = proveedorRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Proveedor no encontrado con ID: " + id));

        if (Boolean.TRUE.equals(proveedor.getEstado())) {
            return;
        }

        proveedor.setEstado(true);
        proveedorRepository.save(proveedor);

        auditoriaService.registrarEvento(
                "COMPRAS",
                "REACTIVAR",
                "Proveedor",
                id.toString(),
                "Proveedor reactivado: " + proveedor.getRazonSocial()
        );
    }

    @Transactional(readOnly = true)
    public ProveedorResponse obtenerPorId(UUID id) {

        Proveedor proveedor = proveedorRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Proveedor no encontrado con ID: " + id));

        return convertirProveedorAResponse(proveedor);
    }

    @Transactional(readOnly = true)
    public List<ProveedorResponse> listarTodos() {

        return convertirListAResponse(
                proveedorRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<ProveedorResponse> listarPorEstado(Boolean estado) {

        return convertirListAResponse(
                proveedorRepository.findByEstado(estado));
    }

    public ProveedorResponse convertirProveedorAResponse(
            Proveedor proveedor) {

        return new ProveedorResponse(
                proveedor.getId(),
                proveedor.getTipoDocumento(),
                proveedor.getNumeroDocumento(),
                proveedor.getRazonSocial(),
                proveedor.getNombreComercial(),
                proveedor.getCorreoElectronico(),
                proveedor.getTelefono(),
                proveedor.getPais(),
                proveedor.getDireccion(),
                proveedor.getContacto(),
                proveedor.getEstado()
        );
    }

    public List<ProveedorResponse> convertirListAResponse(
            List<Proveedor> proveedores) {

        List<ProveedorResponse> responses = new ArrayList<>();

        for (Proveedor proveedor : proveedores) {
            responses.add(convertirProveedorAResponse(proveedor));
        }

        return responses;
    }
}