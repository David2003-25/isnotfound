package com.bastard.isnotfound.service.catalogo;

import com.bastard.isnotfound.dto.catalogo.request.ActualizarUnidadMedidaRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearUnidadMedidaRequest;
import com.bastard.isnotfound.dto.catalogo.response.UnidadMedidaResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.model.catalogo.UnidadMedida;
import com.bastard.isnotfound.repository.catalogo.UnidadMedidaRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UnidadMedidaService {

    private final UnidadMedidaRepository unidadMedidaRepository;
    private final AuditoriaService auditoriaService;

    @Transactional
    public UnidadMedidaResponse crearUnidadMedida(CrearUnidadMedidaRequest request) {
        String codigo = request.codigo().trim().toUpperCase();
        if (unidadMedidaRepository.existsByCodigo(codigo)) {
            throw new RecursoDuplicadoException("Ya existe una unidad de medida con el código: " + codigo);
        }
        UnidadMedida unidad = new UnidadMedida();
        unidad.setNombre(request.nombre().trim());
        unidad.setCodigo(codigo);
        unidad.setEstado(true);

        UnidadMedida guardada = unidadMedidaRepository.save(unidad);
        auditoriaService.registrarEvento("PRODUCTOS", "CREAR", "UnidadMedida", guardada.getId().toString(),
                "Unidad de medida creada: " + guardada.getCodigo());
        return convertirUnidadMedidaAResponse(guardada);
    }

    @Transactional
    public UnidadMedidaResponse actualizarUnidadMedida(ActualizarUnidadMedidaRequest request) {
        UnidadMedida unidad = unidadMedidaRepository.findById(request.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Unidad de medida no encontrada con ID: " + request.id()));

        if (request.codigo() != null && !request.codigo().isBlank() && !request.codigo().equalsIgnoreCase(unidad.getCodigo())) {
            String nuevoCodigo = request.codigo().trim().toUpperCase();
            if (unidadMedidaRepository.existsByCodigo(nuevoCodigo)) {
                throw new RecursoDuplicadoException("Ya existe una unidad de medida con el código: " + nuevoCodigo);
            }
            unidad.setCodigo(nuevoCodigo);
        }
        if (request.nombre() != null && !request.nombre().isBlank()) {
            unidad.setNombre(request.nombre().trim());
        }

        UnidadMedida guardada = unidadMedidaRepository.save(unidad);
        auditoriaService.registrarEvento("PRODUCTOS", "ACTUALIZAR", "UnidadMedida", guardada.getId().toString(),
                "Unidad de medida actualizada: " + guardada.getCodigo());
        return convertirUnidadMedidaAResponse(guardada);
    }

    @Transactional
    public void desactivarUnidadMedida(Integer id) {
        UnidadMedida unidad = unidadMedidaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Unidad de medida no encontrada con ID: " + id));
        unidad.setEstado(false);
        unidadMedidaRepository.save(unidad);
        auditoriaService.registrarEvento("PRODUCTOS", "DESACTIVAR", "UnidadMedida", id.toString(),
                "Unidad de medida desactivada: " + unidad.getCodigo());
    }

    @Transactional
    public void reactivarUnidadMedida(Integer id) {
        UnidadMedida unidad = unidadMedidaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Unidad de medida no encontrada con ID: " + id));
        unidad.setEstado(true);
        unidadMedidaRepository.save(unidad);
        auditoriaService.registrarEvento("PRODUCTOS", "REACTIVAR", "UnidadMedida", id.toString(),
                "Unidad de medida reactivada: " + unidad.getCodigo());
    }

    @Transactional(readOnly = true)
    public UnidadMedidaResponse obtenerPorId(Integer id) {
        UnidadMedida unidad = unidadMedidaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Unidad de medida no encontrada con ID: " + id));
        return convertirUnidadMedidaAResponse(unidad);
    }

    @Transactional(readOnly = true)
    public List<UnidadMedidaResponse> listarTodas() {
        return convertirListAResponse(unidadMedidaRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<UnidadMedidaResponse> listarActivas() {
        return convertirListAResponse(unidadMedidaRepository.findByEstadoTrue());
    }

    public UnidadMedidaResponse convertirUnidadMedidaAResponse(UnidadMedida unidad) {
        return new UnidadMedidaResponse(
                unidad.getId(),
                unidad.getNombre(),
                unidad.getCodigo(),
                unidad.getEstado()
        );
    }

    public List<UnidadMedidaResponse> convertirListAResponse(List<UnidadMedida> unidades) {
        List<UnidadMedidaResponse> responses = new ArrayList<>();
        for (UnidadMedida u : unidades) {
            responses.add(convertirUnidadMedidaAResponse(u));
        }
        return responses;
    }
}
