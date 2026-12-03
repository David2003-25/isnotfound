package com.bastard.isnotfound.service.catalogo;

import com.bastard.isnotfound.dto.catalogo.request.ActualizarCategoriaRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearCategoriaRequest;
import com.bastard.isnotfound.dto.catalogo.response.CategoriaResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.model.catalogo.Categoria;
import com.bastard.isnotfound.repository.catalogo.CategoriaRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final AuditoriaService auditoriaService;

    @Transactional
    public CategoriaResponse crearCategoria(CrearCategoriaRequest request) {

        String nombre = request.nombre().trim();

        if (categoriaRepository.existsByNombre(nombre)) {
            throw new RecursoDuplicadoException(
                    "Ya existe una categoría con el nombre: " + nombre);
        }

        Categoria categoria = new Categoria();

        categoria.setNombre(nombre);
        categoria.setDescripcion(request.descripcion());
        categoria.setEstado(true);

        Categoria guardada = categoriaRepository.save(categoria);

        auditoriaService.registrarEvento(
                "PRODUCTOS",
                "REGISTRAR",
                "Categoria",
                guardada.getId().toString(),
                "Categoría registrada: " + guardada.getNombre()
        );

        return convertirCategoriaAResponse(guardada);
    }

    @Transactional
    public CategoriaResponse actualizarCategoria(
            ActualizarCategoriaRequest request) {

        Categoria categoria = categoriaRepository.findById(request.id())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Categoría no encontrada con ID: " + request.id()));

        if (request.nombre() != null && !request.nombre().isBlank()) {

            String nuevoNombre = request.nombre().trim();

            if (!nuevoNombre.equalsIgnoreCase(categoria.getNombre())) {

                if (categoriaRepository.existsByNombre(nuevoNombre)) {
                    throw new RecursoDuplicadoException(
                            "Ya existe una categoría con el nombre: " + nuevoNombre);
                }

                categoria.setNombre(nuevoNombre);
            }
        }

        if (request.descripcion() != null) {
            categoria.setDescripcion(request.descripcion());
        }

        Categoria guardada = categoriaRepository.save(categoria);

        auditoriaService.registrarEvento(
                "PRODUCTOS",
                "ACTUALIZAR",
                "Categoria",
                guardada.getId().toString(),
                "Categoría actualizada: " + guardada.getNombre()
        );

        return convertirCategoriaAResponse(guardada);
    }

    @Transactional
    public void desactivarCategoria(Integer id) {

        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Categoría no encontrada con ID: " + id));

        if (!Boolean.TRUE.equals(categoria.getEstado())) {
            return;
        }

        categoria.setEstado(false);
        categoriaRepository.save(categoria);

        auditoriaService.registrarEvento(
                "PRODUCTOS",
                "DESACTIVAR",
                "Categoria",
                id.toString(),
                "Categoría desactivada: " + categoria.getNombre()
        );
    }

    @Transactional
    public void reactivarCategoria(Integer id) {

        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Categoría no encontrada con ID: " + id));

        if (Boolean.TRUE.equals(categoria.getEstado())) {
            return;
        }

        categoria.setEstado(true);
        categoriaRepository.save(categoria);

        auditoriaService.registrarEvento(
                "PRODUCTOS",
                "REACTIVAR",
                "Categoria",
                id.toString(),
                "Categoría reactivada: " + categoria.getNombre()
        );
    }

    @Transactional(readOnly = true)
    public CategoriaResponse obtenerPorId(Integer id) {

        Categoria categoria = categoriaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Categoría no encontrada con ID: " + id));

        return convertirCategoriaAResponse(categoria);
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listarTodas() {

        return convertirListAResponse(
                categoriaRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listarActivas() {

        return convertirListAResponse(
                categoriaRepository.findByEstado(true));
    }

    public CategoriaResponse convertirCategoriaAResponse(
            Categoria categoria) {

        return new CategoriaResponse(
                categoria.getId(),
                categoria.getNombre(),
                categoria.getDescripcion(),
                categoria.getEstado()
        );
    }

    public List<CategoriaResponse> convertirListAResponse(
            List<Categoria> categorias) {

        List<CategoriaResponse> responses = new ArrayList<>();

        for (Categoria categoria : categorias) {
            responses.add(convertirCategoriaAResponse(categoria));
        }

        return responses;
    }
}