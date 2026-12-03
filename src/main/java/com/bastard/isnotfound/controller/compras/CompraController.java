package com.bastard.isnotfound.controller.compras;

import com.bastard.isnotfound.dto.compras.request.RegistrarCompraRequest;
import com.bastard.isnotfound.service.compras.CompraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/compra")
@PreAuthorize("hasAuthority('COMPRAS')")
@RequiredArgsConstructor
public class CompraController {

    private final CompraService compraService;

    @GetMapping("/listarTodo")
    public ResponseEntity<?> listarCompras() {
        return ResponseEntity.ok(compraService.listarTodas());
    }

    @GetMapping("/buscar/{id}")
    public ResponseEntity<?> consultaCompra(@PathVariable UUID id) {
        return ResponseEntity.ok(compraService.obtenerPorId(id));
    }

    @GetMapping("/listarPorProveedor/{proveedorId}")
    public ResponseEntity<?> listarPorProveedor(@PathVariable UUID proveedorId) {
        return ResponseEntity.ok(compraService.listarPorProveedor(proveedorId));
    }

    @GetMapping("/{id}/detalles")
    public ResponseEntity<?> listarDetalles(@PathVariable UUID id) {
        return ResponseEntity.ok(compraService.listarDetalles(id));
    }

    @PostMapping("/registrar")
    public ResponseEntity<?> registrarCompra(@Valid @RequestBody RegistrarCompraRequest request) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED)
                .body(compraService.registrarCompra(request));
    }
}
