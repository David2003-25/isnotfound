package com.bastard.isnotfound.controller.empresa;

import com.bastard.isnotfound.dto.empresa.request.ActualizarSucursalRequest;
import com.bastard.isnotfound.dto.empresa.request.CrearSucursalRequest;
import com.bastard.isnotfound.service.empresa.SucursalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/sucursal")
@RequiredArgsConstructor
public class SucursalController {

    private final SucursalService sucursalService;

    @GetMapping("/listarTodo")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'USUARIOS')")
    public ResponseEntity<?> listarSucursales() {
        return ResponseEntity.ok(sucursalService.listarTodas());
    }

    @GetMapping("/buscar/{id}")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'USUARIOS')")
    public ResponseEntity<?> consultaSucursal(@PathVariable UUID id) {
        return ResponseEntity.ok(sucursalService.obtenerPorId(id));
    }

    @GetMapping("/listarPorEmpresa/{empresaId}")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'USUARIOS')")
    public ResponseEntity<?> listarPorEmpresa(@PathVariable UUID empresaId) {
        return ResponseEntity.ok(sucursalService.listarPorEmpresa(empresaId));
    }

    @GetMapping("/listarActivas")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'USUARIOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarSucursalesActivas() {
        return ResponseEntity.ok(sucursalService.listarPorEstado(true));
    }

    @PostMapping("/registrar")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> registrarSucursal(@Valid @RequestBody CrearSucursalRequest request) {
        sucursalService.registrarSucursal(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/actualizar")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> actualizarSucursal(@Valid @RequestBody ActualizarSucursalRequest request) {
        sucursalService.actualizarSucursal(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/desactivar/{id}")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> desactivarSucursal(@PathVariable UUID id) {
        sucursalService.desactivarSucursal(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{id}")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> activarSucursal(@PathVariable UUID id) {
        sucursalService.reactivarSucursal(id);
        return ResponseEntity.noContent().build();
    }
}
