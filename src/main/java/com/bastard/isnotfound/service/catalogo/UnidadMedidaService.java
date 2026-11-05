package com.bastard.isnotfound.service.catalogo;

import com.bastard.isnotfound.model.catalogo.UnidadMedida;
import com.bastard.isnotfound.repository.catalogo.UnidadMedidaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UnidadMedidaService {

    private final UnidadMedidaRepository unidadMedidaRepository;

    public UnidadMedida crearUnidadMedida(String nombre, String codigo) {
        if (unidadMedidaRepository.existsByCodigo(codigo)) {
            throw new IllegalArgumentException("Ya existe una unidad de medida con el código: " + codigo);
        }
        UnidadMedida unidad = new UnidadMedida();
        unidad.setNombre(nombre.trim());
        unidad.setCodigo(codigo.trim().toUpperCase());
        return unidadMedidaRepository.save(unidad);
    }

    public UnidadMedida actualizarUnidadMedida(Integer id, String nombre, String codigo) {
        UnidadMedida unidad = unidadMedidaRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Unidad de medida no encontrada con ID: " + id));

        if (codigo != null && !codigo.equalsIgnoreCase(unidad.getCodigo())) {
            if (unidadMedidaRepository.existsByCodigo(codigo)) {
                throw new IllegalArgumentException("Ya existe una unidad de medida con el código: " + codigo);
            }
            unidad.setCodigo(codigo.trim().toUpperCase());
        }
        if (nombre != null) {
            unidad.setNombre(nombre.trim());
        }
        return unidadMedidaRepository.save(unidad);
    }

    public UnidadMedida obtenerPorId(Integer id) {
        return unidadMedidaRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Unidad de medida no encontrada con ID: " + id));
    }

    public List<UnidadMedida> listarTodas() {
        return unidadMedidaRepository.findAll();
    }
}

