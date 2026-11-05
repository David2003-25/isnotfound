package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.seguridad.SesionRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final SesionRepository sesionRepository;
    private final PasswordEncoder passwordEncoder;

    public static class LoginResult {
        private final Usuario usuario;
        private final Sesion sesion;
        private final String tokenPlano;

        public LoginResult(Usuario usuario, Sesion sesion, String tokenPlano) {
            this.usuario = usuario;
            this.sesion = sesion;
            this.tokenPlano = tokenPlano;
        }

        public Usuario getUsuario() { return usuario; }
        public Sesion getSesion() { return sesion; }
        public String getTokenPlano() { return tokenPlano; }
    }

    public LoginResult iniciarSesion(String correo, String passwordPlana, String ip, String userAgent) {
        // RN001: Autenticación por correo y contraseña
        Usuario usuario = usuarioRepository.findByCorreo(correo.toLowerCase().trim())
            .orElseThrow(() -> new IllegalArgumentException("Credenciales incorrectas"));

        // RN004: Un usuario desactivado no podrá acceder al sistema
        if (Boolean.FALSE.equals(usuario.getEstado())) {
            throw new IllegalStateException("El usuario se encuentra inactivo. Comuníquese con el administrador.");
        }

        if (!passwordEncoder.matches(passwordPlana, usuario.getPasswordHash())) {
            throw new IllegalArgumentException("Credenciales incorrectas");
        }

        // Generar token opaco y su hash SHA-256 para almacenamiento seguro
        String tokenPlano = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        byte[] tokenHash = calcularSha256(tokenPlano);

        // RN007: Registro de sesión
        Sesion sesion = new Sesion();
        sesion.setUsuario(usuario);
        sesion.setToken(tokenHash);
        sesion.setFechaInicio(LocalDateTime.now());
        sesion.setFechaVencimiento(LocalDateTime.now().plusHours(12));
        sesion.setIp(ip);
        sesion.setUserAgent(userAgent);
        sesion.setEstado(true);
        sesion.setUltimaActividad(LocalDateTime.now());

        Sesion sesionGuardada = sesionRepository.save(sesion);
        return new LoginResult(usuario, sesionGuardada, tokenPlano);
    }

    public void cerrarSesion(String tokenPlano) {
        byte[] tokenHash = calcularSha256(tokenPlano);
        sesionRepository.findByTokenAndEstadoTrue(tokenHash).ifPresent(sesion -> {
            sesion.setEstado(false);
            sesion.setUltimaActividad(LocalDateTime.now());
            sesionRepository.save(sesion);
        });
    }

    public Optional<Sesion> validarSesion(String tokenPlano) {
        byte[] tokenHash = calcularSha256(tokenPlano);
        Optional<Sesion> sesionOpt = sesionRepository.findByTokenAndEstadoTrue(tokenHash);
        if (sesionOpt.isPresent()) {
            Sesion sesion = sesionOpt.get();
            if (sesion.getFechaVencimiento().isBefore(LocalDateTime.now())) {
                sesion.setEstado(false);
                sesionRepository.save(sesion);
                return Optional.empty();
            }
            sesion.setUltimaActividad(LocalDateTime.now());
            sesionRepository.save(sesion);
            return Optional.of(sesion);
        }
        return Optional.empty();
    }

    private byte[] calcularSha256(String texto) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(texto.getBytes());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Error al generar hash SHA-256", e);
        }
    }
}

