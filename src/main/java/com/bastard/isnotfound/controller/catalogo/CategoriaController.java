package com.bastard.isnotfound.controller.catalogo;

import com.bastard.isnotfound.dto.catalogo.request.ActualizarCategoriaRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearCategoriaRequest;
import com.bastard.isnotfound.service.catalogo.CategoriaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/categoria")
@RequiredArgsConstructor
public class CategoriaController {

    private final CategoriaService categoriaService;

    @GetMapping("/listarTodo")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarCategorias() {
        return ResponseEntity.ok(categoriaService.listarTodas());
    }

    @GetMapping("/listarActivas")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarCategoriasActivas() {
        return ResponseEntity.ok(categoriaService.listarActivas());
    }

    @GetMapping("/buscar/{id}")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> consultaCategoria(@PathVariable Integer id) {
        return ResponseEntity.ok(categoriaService.obtenerPorId(id));
    }

    @PostMapping("/registrar")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> registrarCategoria(@Valid @RequestBody CrearCategoriaRequest request) {
        categoriaService.crearCategoria(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/actualizar")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> actualizarCategoria(@Valid @RequestBody ActualizarCategoriaRequest request) {
        categoriaService.actualizarCategoria(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/desactivar/{id}")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> desactivarCategoria(@PathVariable Integer id) {
        categoriaService.desactivarCategoria(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{id}")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> activarCategoria(@PathVariable Integer id) {
        categoriaService.reactivarCategoria(id);
        return ResponseEntity.noContent().build();
    }
}
