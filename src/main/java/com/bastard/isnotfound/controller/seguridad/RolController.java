package com.bastard.isnotfound.controller.seguridad;

import com.bastard.isnotfound.dto.seguridad.request.ActualizarRolRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearRolRequest;
import com.bastard.isnotfound.dto.seguridad.response.RolDetalleResponse;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.service.seguridad.RolService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/rol")
@PreAuthorize("hasAuthority('USUARIOS')")
@RequiredArgsConstructor
public class RolController {

    private final RolService rolService;
    private final ModuloRepository moduloRepository;

    @GetMapping("/listarTodo")
    public ResponseEntity<List<RolDetalleResponse>> listarTodos() {
        return ResponseEntity.ok(rolService.listarTodos());
    }

    @GetMapping("/buscar/{id}")
    public ResponseEntity<RolDetalleResponse> buscarPorId(@PathVariable UUID id) {
        return ResponseEntity.ok(rolService.obtenerPorId(id));
    }

    @GetMapping("/modulos")
    public ResponseEntity<?> listarModulos() {
        return ResponseEntity.ok(moduloRepository.findAll());
    }

    @PostMapping("/registrar")
    public ResponseEntity<RolDetalleResponse> registrar(@Valid @RequestBody CrearRolRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(rolService.crearRol(request));
    }

    @PatchMapping("/actualizar")
    public ResponseEntity<RolDetalleResponse> actualizar(@Valid @RequestBody ActualizarRolRequest request) {
        return ResponseEntity.ok(rolService.actualizarRol(request));
    }
}
