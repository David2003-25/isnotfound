package com.bastard.isnotfound.controller.compras;

import com.bastard.isnotfound.dto.compras.request.RegistrarPedidoRequest;
import com.bastard.isnotfound.service.compras.PedidoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/pedido")
@PreAuthorize("hasAuthority('COMPRAS')")
@RequiredArgsConstructor
public class PedidoController {

    private final PedidoService pedidoService;

    @GetMapping("/listarTodo")
    public ResponseEntity<?> listarPedidos() {
        return ResponseEntity.ok(pedidoService.listarTodos());
    }

    @GetMapping("/buscar/{id}")
    public ResponseEntity<?> consultaPedido(@PathVariable UUID id) {
        return ResponseEntity.ok(pedidoService.obtenerPorId(id));
    }

    @GetMapping("/listarPorProveedor/{proveedorId}")
    public ResponseEntity<?> listarPorProveedor(@PathVariable UUID proveedorId) {
        return ResponseEntity.ok(pedidoService.listarPorProveedor(proveedorId));
    }

    @GetMapping("/listarPorEstado")
    public ResponseEntity<?> listarPorEstado(@RequestParam String estado) {
        return ResponseEntity.ok(pedidoService.listarPorEstado(estado));
    }

    @GetMapping("/{id}/detalles")
    public ResponseEntity<?> listarDetalles(@PathVariable UUID id) {
        return ResponseEntity.ok(pedidoService.listarDetalles(id));
    }

    @PostMapping("/registrar")
    public ResponseEntity<?> registrarPedido(@Valid @RequestBody RegistrarPedidoRequest request) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED)
                .body(pedidoService.registrarPedido(request));
    }

    @PatchMapping("/cancelar/{id}")
    public ResponseEntity<?> cancelarPedido(@PathVariable UUID id) {
        pedidoService.cancelarPedido(id);
        return ResponseEntity.noContent().build();
    }
}
