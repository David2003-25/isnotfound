package com.bastard.isnotfound.controller.ventas;

import com.bastard.isnotfound.dto.ventas.request.ActualizarClienteRequest;
import com.bastard.isnotfound.dto.ventas.request.CrearClienteRequest;
import com.bastard.isnotfound.service.ventas.ClienteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/cliente")
@PreAuthorize("hasAuthority('VENTAS')")
@RequiredArgsConstructor
public class ClienteController {

    private final ClienteService clienteService;

    @GetMapping("/listarTodo")
    public ResponseEntity<?> listarClientes() {
        return ResponseEntity.ok(clienteService.listarTodos());
    }

    @GetMapping("/buscar/{id}")
    public ResponseEntity<?> consultaCliente(@PathVariable UUID id) {
        return ResponseEntity.ok(clienteService.obtenerPorId(id));
    }

    @GetMapping("/buscarPorTexto")
    public ResponseEntity<?> buscarPorTexto(@RequestParam String texto) {
        return ResponseEntity.ok(clienteService.buscarPorRazonSocial(texto));
    }

    @GetMapping("/listarActivos")
    public ResponseEntity<?> listarClientesActivos() {
        return ResponseEntity.ok(clienteService.listarPorEstado(true));
    }

    @PostMapping("/registrar")
    public ResponseEntity<?> registrarCliente(@Valid @RequestBody CrearClienteRequest request) {
        clienteService.registrarCliente(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/actualizar")
    public ResponseEntity<?> actualizarCliente(@Valid @RequestBody ActualizarClienteRequest request) {
        clienteService.actualizarCliente(request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/desactivar/{id}")
    public ResponseEntity<?> desactivarCliente(@PathVariable UUID id) {
        clienteService.desactivarCliente(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{id}")
    public ResponseEntity<?> activarCliente(@PathVariable UUID id) {
        clienteService.reactivarCliente(id);
        return ResponseEntity.noContent().build();
    }
}
