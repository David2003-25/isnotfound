package com.bastard.isnotfound.service.empresa;

import com.bastard.isnotfound.dto.empresa.request.ActualizarEmpresaRequest;
import com.bastard.isnotfound.dto.empresa.response.EmpresaResponse;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.empresa.Empresa;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.storage.StorageService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EmpresaService {

    private final EmpresaRepository empresaRepository;
    private final StorageService storageService;
    private final AuditoriaService auditoriaService;
    private final FechaPeruService fechaPeruService;

    private Empresa obtenerUnica() {
        List<Empresa> empresas = empresaRepository.findAll();
        if (empresas.isEmpty()) {
            throw new RecursoNoEncontradoException("No se encontró la configuración principal de la empresa");
        }
        if (empresas.size() > 1) {
            throw new ReglaNegocioException("Configuración inválida: existe más de una empresa registrada");
        }
        return empresas.getFirst();
    }

    @Transactional(readOnly = true)
    public EmpresaResponse obtenerConfiguracionPrincipal() {
        return convertirEmpresaAResponse(obtenerUnica());
    }

    @Transactional(readOnly = true)
    public EmpresaResponse obtenerPorId(UUID id) {
        Empresa empresa = empresaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Empresa no encontrada con ID: " + id));
        return convertirEmpresaAResponse(empresa);
    }

    @Transactional
    public EmpresaResponse actualizarEmpresa(ActualizarEmpresaRequest request) {
        Empresa empresa = obtenerUnica();

        if (request.ruc() != null && !request.ruc().equals(empresa.getRuc())) {
            empresa.setRuc(request.ruc());
        }

        if (request.razonSocial() != null && !request.razonSocial().isBlank()) {
            empresa.setRazonSocial(request.razonSocial().trim());
        }
        if (request.nombreComercial() != null) {
            empresa.setNombreComercial(request.nombreComercial().trim());
        }
        if (request.direccionFiscal() != null) {
            empresa.setDireccionFiscal(request.direccionFiscal().trim());
        }
        if (request.ubigeo() != null) {
            empresa.setUbigeo(request.ubigeo().trim());
        }
        if (request.departamento() != null) {
            empresa.setDepartamento(request.departamento().trim());
        }
        if (request.provincia() != null) {
            empresa.setProvincia(request.provincia().trim());
        }
        if (request.distrito() != null) {
            empresa.setDistrito(request.distrito().trim());
        }
        if (request.telefono() != null) {
            empresa.setTelefono(request.telefono().trim());
        }
        if (request.email() != null && !request.email().isBlank()) {
            empresa.setEmail(request.email().toLowerCase().trim());
        }
        empresa.setModificacion(fechaPeruService.ahora());
        Empresa guardada = empresaRepository.save(empresa);
        auditoriaService.registrarEvento("EMPRESA", "ACTUALIZAR", "Empresa", guardada.getId().toString(),
                "Datos de empresa actualizados");
        return convertirEmpresaAResponse(guardada);
    }

    @Transactional
    public EmpresaResponse subirLogo(MultipartFile archivo) {
        Empresa empresa = obtenerUnica();
        String logoAnterior = empresa.getLogo();
        String nuevoLogo = storageService.guardarArchivo(archivo, "logo");
        empresa.setLogo(nuevoLogo);
        empresa.setModificacion(fechaPeruService.ahora());
        Empresa guardada = empresaRepository.save(empresa);

        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        if (logoAnterior != null && !logoAnterior.isBlank() && !logoAnterior.equals(nuevoLogo)) {
                            storageService.eliminarArchivo(logoAnterior);
                        }
                    }

                    @Override
                    public void afterCompletion(int status) {
                        if (status != STATUS_COMMITTED) {
                            storageService.eliminarArchivo(nuevoLogo);
                        }
                    }
                });

        auditoriaService.registrarEvento("EMPRESA", "SUBIR_LOGO", "Empresa", guardada.getId().toString(),
                "Logo de empresa actualizado");
        return convertirEmpresaAResponse(guardada);
    }

    public EmpresaResponse convertirEmpresaAResponse(Empresa empresa) {
        return new EmpresaResponse(
                empresa.getId(),
                empresa.getRuc(),
                empresa.getRazonSocial(),
                empresa.getNombreComercial(),
                empresa.getDireccionFiscal(),
                empresa.getUbigeo(),
                empresa.getDepartamento(),
                empresa.getProvincia(),
                empresa.getDistrito(),
                empresa.getTelefono(),
                empresa.getEmail(),
                storageService.urlPublica(empresa.getLogo()),
                empresa.getCreacion(),
                empresa.getModificacion());
    }
}
