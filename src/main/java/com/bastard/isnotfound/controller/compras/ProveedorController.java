package com.bastard.isnotfound.controller.compras;

import com.bastard.isnotfound.dto.proveedor.request.ActualizarProveedorRequest;
import com.bastard.isnotfound.dto.proveedor.request.CrearProveedorRequest;
import com.bastard.isnotfound.service.compras.ProveedorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/proveedor")
@RequiredArgsConstructor
public class ProveedorController {

    private final ProveedorService proveedorService;

    @GetMapping("/listarTodo")
    @PreAuthorize("hasAnyAuthority('COMPRAS', 'PRODUCTOS')")
    public ResponseEntity<?> listarProveedores() {
        return ResponseEntity.ok(proveedorService.listarTodos());
    }

    @GetMapping("/buscar/{id}")
    @PreAuthorize("hasAnyAuthority('COMPRAS', 'PRODUCTOS')")
    public ResponseEntity<?> consultaProveedor(@PathVariable UUID id) {
        return ResponseEntity.ok(proveedorService.obtenerPorId(id));
    }

    @GetMapping("/listarActivos")
    @PreAuthorize("hasAnyAuthority('COMPRAS', 'PRODUCTOS')")
    public ResponseEntity<?> listarProveedoresActivos() {
        return ResponseEntity.ok(proveedorService.listarPorEstado(true));
    }

    @PostMapping("/registrar")
    @PreAuthorize("hasAuthority('COMPRAS')")
    public ResponseEntity<?> registrarProveedor(@Valid @RequestBody CrearProveedorRequest request) {
        proveedorService.registrarProveedor(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/actualizar")
    @PreAuthorize("hasAuthority('COMPRAS')")
    public ResponseEntity<?> actualizarProveedor(@Valid @RequestBody ActualizarProveedorRequest request) {
        proveedorService.actualizarProveedor(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/desactivar/{id}")
    @PreAuthorize("hasAuthority('COMPRAS')")
    public ResponseEntity<?> desactivarProveedor(@PathVariable UUID id) {
        proveedorService.desactivarProveedor(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{id}")
    @PreAuthorize("hasAuthority('COMPRAS')")
    public ResponseEntity<?> activarProveedor(@PathVariable UUID id) {
        proveedorService.reactivarProveedor(id);
        return ResponseEntity.noContent().build();
    }
}
