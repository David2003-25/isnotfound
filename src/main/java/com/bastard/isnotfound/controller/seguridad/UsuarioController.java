package com.bastard.isnotfound.controller.seguridad;

import com.bastard.isnotfound.dto.seguridad.request.ActualizarPasswordRequest;
import com.bastard.isnotfound.dto.seguridad.request.ActualizarUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.service.seguridad.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/usuario")
@PreAuthorize("hasAuthority('USUARIOS')")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService usuarioService;

    @GetMapping("/listarTodo")
    public ResponseEntity<?> listarUsuarios() {
        return ResponseEntity.ok(usuarioService.listarTodos());
    }

    @GetMapping("/buscar/{idUsuario}")
    public ResponseEntity<?> consultaUsuario(@PathVariable UUID idUsuario) {
        return ResponseEntity.ok(usuarioService.obtenerPorId(idUsuario));
    }

    @PostMapping("/registrar")
    public ResponseEntity<?> registrarUsuario(@Valid @RequestBody CrearUsuarioRequest usuario) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.registrarUsuario(usuario));
    }

    @PatchMapping("/actualizar")
    public ResponseEntity<?> actualizarUsuario(@Valid @RequestBody ActualizarUsuarioRequest usuarioRequest) {
        usuarioService.actualizarUsuario(usuarioRequest);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/desactivar/{idUsuario}")
    public ResponseEntity<?> desactivarUsuario(@PathVariable UUID idUsuario) {
        usuarioService.desactivarUsuario(idUsuario);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{idUsuario}")
    public ResponseEntity<?> activarUsuario(@PathVariable UUID idUsuario) {
        usuarioService.reactivarUsuario(idUsuario);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/cambiarContrasena/{idUsuario}")
    public ResponseEntity<?> cambiarContrasena(
            @PathVariable UUID idUsuario,
            @Valid @RequestBody ActualizarPasswordRequest request
    ) {
        usuarioService.actualizarPassword(idUsuario, request.passwordPlano());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{idUsuario}/sesiones")
    public ResponseEntity<?> listarSesiones(@PathVariable UUID idUsuario) {
        return ResponseEntity.ok(usuarioService.listarSesiones(idUsuario));
    }

    @PatchMapping("/sesiones/revocar/{sesionId}")
    public ResponseEntity<?> revocarSesion(@PathVariable UUID sesionId) {
        usuarioService.revocarSesion(sesionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/listarPorSucursal/{idSucursal}")
    public ResponseEntity<?> listarUsuariosPorSucursal(@PathVariable UUID idSucursal) {
        return ResponseEntity.ok(usuarioService.listarPorSucursal(idSucursal));
    }

    @GetMapping("/listarActivos")
    public ResponseEntity<?> listarUsuariosActivos() {
        return ResponseEntity.ok(usuarioService.listarPorEstado(true));
    }

    @GetMapping("/listarConTexto")
    public ResponseEntity<?> listarUsuariosConTexto(@RequestParam String texto) {
        return ResponseEntity.ok(usuarioService.buscarPorTexto(texto));
    }
}
