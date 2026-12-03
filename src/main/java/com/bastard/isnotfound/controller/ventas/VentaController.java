package com.bastard.isnotfound.controller.ventas;

import com.bastard.isnotfound.dto.ventas.request.RegistrarVentaRequest;
import com.bastard.isnotfound.service.ventas.VentaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/venta")
@PreAuthorize("hasAuthority('VENTAS')")
@RequiredArgsConstructor
public class VentaController {

    private final VentaService ventaService;

    @GetMapping("/listarTodo")
    public ResponseEntity<?> listarVentas() {
        return ResponseEntity.ok(ventaService.listarTodas());
    }

    @GetMapping("/buscar/{id}")
    public ResponseEntity<?> consultaVenta(@PathVariable UUID id) {
        return ResponseEntity.ok(ventaService.obtenerPorId(id));
    }

    @GetMapping("/buscarPorNumero/{numero}")
    public ResponseEntity<?> consultaVentaPorNumero(@PathVariable String numero) {
        return ResponseEntity.ok(ventaService.obtenerPorNumero(numero));
    }

    @GetMapping("/listarPorCliente/{clienteId}")
    public ResponseEntity<?> listarPorCliente(@PathVariable UUID clienteId) {
        return ResponseEntity.ok(ventaService.listarPorCliente(clienteId));
    }

    @GetMapping("/listarPorEstado")
    public ResponseEntity<?> listarPorEstado(@RequestParam String estado) {
        return ResponseEntity.ok(ventaService.listarPorEstado(estado));
    }

    @GetMapping("/{id}/detalles")
    public ResponseEntity<?> listarDetalles(@PathVariable UUID id) {
        return ResponseEntity.ok(ventaService.listarDetalles(id));
    }

    @GetMapping("/pendientesDespacho")
    @PreAuthorize("hasAnyAuthority('VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarPendientesDespacho() {
        return ResponseEntity.ok(ventaService.listarPendientesDespacho());
    }

    @GetMapping("/{id}/pendientesDespacho")
    @PreAuthorize("hasAnyAuthority('VENTAS', 'ALMACENES')")
    public ResponseEntity<?> obtenerPendientesDespacho(@PathVariable UUID id) {
        return ResponseEntity.ok(ventaService.obtenerPendientesDespacho(id));
    }

    @GetMapping("/{id}/cantidadesDevolvibles")
    @PreAuthorize("hasAnyAuthority('VENTAS', 'ALMACENES')")
    public ResponseEntity<?> obtenerCantidadesDevolvibles(@PathVariable UUID id) {
        return ResponseEntity.ok(ventaService.obtenerCantidadesDevolvibles(id));
    }

    @PostMapping("/registrar")
    public ResponseEntity<?> registrarVenta(@Valid @RequestBody RegistrarVentaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ventaService.registrarVenta(request));
    }
}
