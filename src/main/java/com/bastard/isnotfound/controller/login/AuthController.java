package com.bastard.isnotfound.controller.login;

import org.springframework.web.bind.annotation.RestController;

import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.bastard.isnotfound.dto.seguridad.response.LoginResponse;
import com.bastard.isnotfound.service.seguridad.AuthService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> iniciarSesion(
            @Valid @RequestBody InicioSesionRequest credenciales) {
        LoginResponse respuesta = authService.iniciarSesion(credenciales);
        return ResponseEntity.ok(respuesta);
    }

    @PostMapping("/logout/{jti}")
    public ResponseEntity<?> postMethodName(@PathVariable String jti) {
        authService.cerrarSesion(jti);
        return ResponseEntity.noContent().build();
    }

}
