package com.bastard.isnotfound.controller.catalogo;

import com.bastard.isnotfound.dto.catalogo.request.ActualizarPresentacionRequest;
import com.bastard.isnotfound.dto.catalogo.request.ActualizarProductoRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearPresentacionRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearProductoRequest;
import com.bastard.isnotfound.service.catalogo.ProductoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/producto")
@RequiredArgsConstructor
public class ProductoController {

    private final ProductoService productoService;

    @GetMapping("/listarTodo")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarProductos() {
        return ResponseEntity.ok(productoService.listarTodos());
    }

    @GetMapping("/buscar/{id}")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> consultaProducto(@PathVariable UUID id) {
        return ResponseEntity.ok(productoService.obtenerPorId(id));
    }

    @GetMapping("/buscarPorCodigo/{codigo}")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> consultaProductoPorCodigo(@PathVariable String codigo) {
        return ResponseEntity.ok(productoService.obtenerPorCodigo(codigo));
    }

    @GetMapping("/listarPorCategoria/{categoriaId}")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarPorCategoria(@PathVariable Integer categoriaId) {
        return ResponseEntity.ok(productoService.listarPorCategoria(categoriaId));
    }

    @GetMapping("/listarActivos")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarProductosActivos() {
        return ResponseEntity.ok(productoService.listarPorEstado(true));
    }

    @GetMapping("/alertas/bajoStock")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> listarProductosConBajoStock() {
        return ResponseEntity.ok(productoService.listarProductosConBajoStock());
    }

    @PostMapping("/registrar")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> registrarProducto(@Valid @RequestBody CrearProductoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productoService.crearProducto(request));
    }

    @PatchMapping("/actualizar")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> actualizarProducto(@Valid @RequestBody ActualizarProductoRequest request) {
        return ResponseEntity.ok(productoService.actualizarProducto(request));
    }

    @PostMapping(value = "/{id}/foto", consumes = "multipart/form-data")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> subirFotoProducto(
            @PathVariable UUID id,
            @RequestParam("foto") MultipartFile foto) {
        return ResponseEntity.ok(productoService.subirFotoProducto(id, foto));
    }

    @PatchMapping("/desactivar/{id}")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> desactivarProducto(@PathVariable UUID id) {
        productoService.desactivarProducto(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{id}")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> activarProducto(@PathVariable UUID id) {
        productoService.reactivarProducto(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/presentaciones/registrar")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> registrarPresentacion(@Valid @RequestBody CrearPresentacionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productoService.agregarPresentacion(request));
    }

    @PatchMapping("/presentaciones/actualizar")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> actualizarPresentacion(@Valid @RequestBody ActualizarPresentacionRequest request) {
        return ResponseEntity.ok(productoService.actualizarPresentacion(request));
    }

    @PatchMapping("/presentaciones/desactivar/{presentacionId}")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> desactivarPresentacion(@PathVariable UUID presentacionId) {
        productoService.desactivarPresentacion(presentacionId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/presentaciones/activar/{presentacionId}")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> activarPresentacion(@PathVariable UUID presentacionId) {
        productoService.reactivarPresentacion(presentacionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/presentaciones")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarPresentaciones(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "true") boolean soloActivas
    ) {
        return ResponseEntity.ok(productoService.listarPresentaciones(id, soloActivas));
    }
}
