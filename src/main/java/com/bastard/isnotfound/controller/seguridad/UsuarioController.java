package com.bastard.isnotfound.controller.seguridad;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

import com.bastard.isnotfound.dto.seguridad.request.ActualizarUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.service.seguridad.UsuarioService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;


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
        usuarioService.registrarUsuario(usuario);  
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/actualizar")
    public ResponseEntity<?> actualizarUsuario(@RequestBody ActualizarUsuarioRequest usuarioRequest) {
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

    @PatchMapping("/cambiarContraseña/{idUsuario}")
    public ResponseEntity<?> actualizarUsuario(
        @PathVariable UUID idUsuario,
        @RequestBody String passwordPlano
    ) {
        usuarioService.actualizarPassword(idUsuario, passwordPlano);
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
