package com.bastard.isnotfound.controller.logistica;

import com.bastard.isnotfound.dto.logistica.request.EvaluarDevolucionRequest;
import com.bastard.isnotfound.dto.logistica.request.RegistrarDevolucionRequest;
import com.bastard.isnotfound.dto.logistica.response.DevolucionResponse;
import com.bastard.isnotfound.service.logistica.DevolucionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/devolucion")
@RequiredArgsConstructor
public class DevolucionController {

    private final DevolucionService devolucionService;

    @GetMapping("/listarTodo")
    @PreAuthorize("hasAnyAuthority('ALMACENES', 'VENTAS')")
    public ResponseEntity<List<DevolucionResponse>> listarTodas() {
        return ResponseEntity.ok(devolucionService.listarTodas());
    }

    @GetMapping("/buscar/{id}")
    @PreAuthorize("hasAnyAuthority('ALMACENES', 'VENTAS')")
    public ResponseEntity<DevolucionResponse> buscarPorId(@PathVariable UUID id) {
        return ResponseEntity.ok(devolucionService.obtenerPorId(id));
    }

    @GetMapping("/listarPorVenta/{ventaId}")
    @PreAuthorize("hasAnyAuthority('ALMACENES', 'VENTAS')")
    public ResponseEntity<List<DevolucionResponse>> listarPorVenta(@PathVariable UUID ventaId) {
        return ResponseEntity.ok(devolucionService.listarPorVenta(ventaId));
    }

    @PostMapping("/registrar")
    @PreAuthorize("hasAuthority('ALMACENES')")
    public ResponseEntity<DevolucionResponse> registrarDevolucion(@Valid @RequestBody RegistrarDevolucionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(devolucionService.registrarDevolucion(request));
    }

    @PatchMapping("/evaluar/{id}")
    @PreAuthorize("hasAuthority('ALMACENES')")
    public ResponseEntity<DevolucionResponse> evaluarDevolucion(
            @PathVariable UUID id,
            @Valid @RequestBody EvaluarDevolucionRequest request) {
        return ResponseEntity.ok(devolucionService.evaluarDevolucion(id, request));
    }
}
