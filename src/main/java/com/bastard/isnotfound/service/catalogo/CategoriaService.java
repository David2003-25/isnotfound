package com.bastard.isnotfound.service.catalogo;

import com.bastard.isnotfound.model.catalogo.Categoria;
import com.bastard.isnotfound.repository.catalogo.CategoriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;

    public Categoria crearCategoria(String nombre, String descripcion) {
        if (categoriaRepository.existsByNombre(nombre)) {
            throw new IllegalArgumentException("Ya existe una categoría con el nombre: " + nombre);
        }
        Categoria categoria = new Categoria();
        categoria.setNombre(nombre.trim());
        categoria.setDescripcion(descripcion);
        categoria.setEstado(true);
        return categoriaRepository.save(categoria);
    }

    public Categoria actualizarCategoria(Integer id, String nombre, String descripcion) {
        Categoria categoria = categoriaRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada con ID: " + id));

        if (nombre != null && !nombre.equalsIgnoreCase(categoria.getNombre())) {
            if (categoriaRepository.existsByNombre(nombre)) {
                throw new IllegalArgumentException("Ya existe una categoría con el nombre: " + nombre);
            }
            categoria.setNombre(nombre.trim());
        }
        if (descripcion != null) {
            categoria.setDescripcion(descripcion);
        }
        return categoriaRepository.save(categoria);
    }

    public void desactivarCategoria(Integer id) {
        Categoria categoria = categoriaRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada con ID: " + id));
        categoria.setEstado(false);
        categoriaRepository.save(categoria);
    }

    public void reactivarCategoria(Integer id) {
        Categoria categoria = categoriaRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada con ID: " + id));
        categoria.setEstado(true);
        categoriaRepository.save(categoria);
    }

    public Categoria obtenerPorId(Integer id) {
        return categoriaRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Categoría no encontrada con ID: " + id));
    }

    public List<Categoria> listarTodas() {
        return categoriaRepository.findAll();
    }

    public List<Categoria> listarActivas() {
        return categoriaRepository.findByEstado(true);
    }
}

