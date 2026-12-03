package com.bastard.isnotfound.controller.login;

import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.bastard.isnotfound.dto.seguridad.response.LoginResponse;
import com.bastard.isnotfound.dto.seguridad.response.UsuarioTokenResponse;
import com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada;
import com.bastard.isnotfound.service.seguridad.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> iniciarSesion(
            @Valid @RequestBody InicioSesionRequest credenciales,
            HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        String userAgent = request.getHeader("User-Agent");
        if (userAgent == null || userAgent.isBlank()) {
            userAgent = "Desconocido";
        }
        LoginResponse respuesta = authService.iniciarSesion(credenciales, ip, userAgent);
        return ResponseEntity.ok(respuesta);
    }

    @GetMapping("/me")
    public ResponseEntity<UsuarioTokenResponse> obtenerUsuarioActual(
            @AuthenticationPrincipal SesionAutenticada sesion) {
        return ResponseEntity.ok(authService.obtenerUsuarioActual(sesion.idUsuario()));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> cerrarSesion(@AuthenticationPrincipal SesionAutenticada sesion) {
        authService.cerrarSesion(sesion.jti());
        return ResponseEntity.noContent().build();
    }
}
