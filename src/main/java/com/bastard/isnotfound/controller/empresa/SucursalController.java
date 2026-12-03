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
@PreAuthorize("hasAuthority('EMPRESA')")
@RequiredArgsConstructor
public class SucursalController {

    private final SucursalService sucursalService;

    @GetMapping("/listarTodo")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'USUARIO')")
    public ResponseEntity<?> listarSucursales() {
        return ResponseEntity.ok(sucursalService.listarTodas());
    }

    @GetMapping("/buscar/{id}")
    public ResponseEntity<?> consultaSucursal(@PathVariable UUID id) {
        return ResponseEntity.ok(sucursalService.obtenerPorId(id));
    }

    @GetMapping("/listarPorEmpresa/{empresaId}")
    public ResponseEntity<?> listarPorEmpresa(@PathVariable UUID empresaId) {
        return ResponseEntity.ok(sucursalService.listarPorEmpresa(empresaId));
    }

    @GetMapping("/listarActivas")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarSucursalesActivas() {
        return ResponseEntity.ok(sucursalService.listarPorEstado(true));
    }

    @PostMapping("/registrar")
    public ResponseEntity<?> registrarSucursal(@Valid @RequestBody CrearSucursalRequest request) {
        sucursalService.registrarSucursal(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/actualizar")
    public ResponseEntity<?> actualizarSucursal(@Valid @RequestBody ActualizarSucursalRequest request) {
        sucursalService.actualizarSucursal(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/desactivar/{id}")
    public ResponseEntity<?> desactivarSucursal(@PathVariable UUID id) {
        sucursalService.desactivarSucursal(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{id}")
    public ResponseEntity<?> activarSucursal(@PathVariable UUID id) {
        sucursalService.reactivarSucursal(id);
        return ResponseEntity.noContent().build();
    }
}
