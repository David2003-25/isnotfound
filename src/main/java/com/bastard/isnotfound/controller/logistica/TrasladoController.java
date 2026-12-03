package com.bastard.isnotfound.controller.logistica;

import com.bastard.isnotfound.dto.logistica.request.RegistrarTrasladoRequest;
import com.bastard.isnotfound.dto.logistica.response.TrasladoResponse;
import com.bastard.isnotfound.service.logistica.TrasladoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/traslado")
@PreAuthorize("hasAuthority('ALMACENES')")
@RequiredArgsConstructor
public class TrasladoController {

    private final TrasladoService trasladoService;

    @GetMapping("/listarTodo")
    public ResponseEntity<List<TrasladoResponse>> listarTodos() {
        return ResponseEntity.ok(trasladoService.listarTodos());
    }

    @GetMapping("/buscar/{id}")
    public ResponseEntity<TrasladoResponse> buscarPorId(@PathVariable UUID id) {
        return ResponseEntity.ok(trasladoService.obtenerPorId(id));
    }

    @PostMapping("/registrar")
    public ResponseEntity<TrasladoResponse> registrarTraslado(@Valid @RequestBody RegistrarTrasladoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(trasladoService.registrarTraslado(request));
    }
}
