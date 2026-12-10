package com.bastard.isnotfound.controller.inventario;

import com.bastard.isnotfound.dto.inventario.request.ActualizarAlmacenRequest;
import com.bastard.isnotfound.dto.inventario.request.CrearAlmacenRequest;
import com.bastard.isnotfound.service.inventario.AlmacenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/almacen")
@RequiredArgsConstructor
public class AlmacenController {

    private final AlmacenService almacenService;

    @GetMapping("/listarTodo")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'ALMACENES', 'COMPRAS', 'VENTAS')")
    public ResponseEntity<?> listarAlmacenes() {
        return ResponseEntity.ok(almacenService.listarTodos());
    }

    @GetMapping("/buscar/{id}")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'ALMACENES', 'COMPRAS', 'VENTAS')")
    public ResponseEntity<?> consultaAlmacen(@PathVariable UUID id) {
        return ResponseEntity.ok(almacenService.obtenerPorId(id));
    }

    @GetMapping("/listarPorSucursal/{sucursalId}")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'ALMACENES', 'COMPRAS', 'VENTAS')")
    public ResponseEntity<?> listarPorSucursal(@PathVariable UUID sucursalId) {
        return ResponseEntity.ok(almacenService.listarPorSucursal(sucursalId));
    }

    @GetMapping("/listarActivos")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'ALMACENES', 'COMPRAS', 'VENTAS')")
    public ResponseEntity<?> listarAlmacenesActivos() {
        return ResponseEntity.ok(almacenService.listarPorEstado(true));
    }

    @GetMapping("/administracion")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> listarAdministrativos(
            @RequestParam(required = false) UUID sucursalId,
            @RequestParam(required = false) Boolean estado) {
        return ResponseEntity.ok(almacenService.listarAdministrativos(sucursalId, estado));
    }

    @GetMapping("/administracion/{id}")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> consultarAdministrativo(@PathVariable UUID id) {
        return ResponseEntity.ok(almacenService.obtenerAdministrativo(id));
    }

    @PostMapping("/registrar")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> registrarAlmacen(@Valid @RequestBody CrearAlmacenRequest request) {
        almacenService.registrarAlmacen(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/actualizar")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> actualizarAlmacen(@Valid @RequestBody ActualizarAlmacenRequest request) {
        almacenService.actualizarAlmacen(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/desactivar/{id}")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> desactivarAlmacen(@PathVariable UUID id) {
        almacenService.desactivarAlmacen(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{id}")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> activarAlmacen(@PathVariable UUID id) {
        almacenService.reactivarAlmacen(id);
        return ResponseEntity.noContent().build();
    }
}
