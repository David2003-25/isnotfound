package com.bastard.isnotfound.controller.catalogo;

import com.bastard.isnotfound.dto.catalogo.request.ActualizarCondicionesProveedorRequest;
import com.bastard.isnotfound.dto.catalogo.request.AsociarProductoProveedorRequest;
import com.bastard.isnotfound.service.catalogo.ProductoProveedorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/producto-proveedor")
@RequiredArgsConstructor
public class ProductoProveedorController {

    private final ProductoProveedorService productoProveedorService;

    @PostMapping("/asociar")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS')")
    public ResponseEntity<?> asociarProductoProveedor(@Valid @RequestBody AsociarProductoProveedorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productoProveedorService.asociarProductoProveedor(request));
    }

    @PatchMapping("/actualizar")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS')")
    public ResponseEntity<?> actualizarCondiciones(@Valid @RequestBody ActualizarCondicionesProveedorRequest request) {
        return ResponseEntity.ok(productoProveedorService.actualizarCondiciones(request));
    }

    @PatchMapping("/desactivar/{id}")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS')")
    public ResponseEntity<?> desactivarAsociacion(@PathVariable UUID id) {
        productoProveedorService.desactivarAsociacion(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{id}")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS')")
    public ResponseEntity<?> reactivarAsociacion(@PathVariable UUID id) {
        productoProveedorService.reactivarAsociacion(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/listarPorProducto/{productoId}")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS')")
    public ResponseEntity<?> listarPorProducto(@PathVariable UUID productoId) {
        return ResponseEntity.ok(productoProveedorService.listarPorProducto(productoId));
    }

    @GetMapping("/listarPorProveedor/{proveedorId}")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS')")
    public ResponseEntity<?> listarPorProveedor(@PathVariable UUID proveedorId) {
        return ResponseEntity.ok(productoProveedorService.listarPorProveedor(proveedorId));
    }
}
