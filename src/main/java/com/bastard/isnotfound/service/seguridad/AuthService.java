package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.repository.seguridad.SesionRepository;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.bastard.isnotfound.dto.seguridad.response.LoginResponse;
import com.bastard.isnotfound.dto.seguridad.response.RolResponse;
import com.bastard.isnotfound.dto.seguridad.response.UsuarioTokenResponse;
import com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada;
import com.bastard.isnotfound.dto.seguridad.sesion.TokenGenerado;
import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final SesionRepository sesionRepository;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;

    public LoginResponse iniciarSesion(InicioSesionRequest credenciales) {
        Usuario usuario = usuarioRepository.findByCorreo(credenciales.correo()).orElse(null);

        if (!usuario.getEstado()) {
            throw new DisabledException("Credenciales Incorrectas");
        }
        if (!passwordEncoder.matches(
                credenciales.passwordPlano(),
                usuario.getPasswordHash())) {

            throw new BadCredentialsException("Credenciales Incorrectas");
        }
        TokenGenerado tokenGenerado = jwtService.generarToken(usuario.getId());
        // crear metodo para crear la sesion
        Sesion sesion = new Sesion();
        sesion.setUsuario(usuario);
        sesion.setJti(tokenGenerado.jti());
        sesion.setFechaVencimiento(LocalDateTime.ofInstant(tokenGenerado.fechaExpiracion(), ZoneId.of("America/Lima")));
        sesion.setIp(credenciales.ip());
        sesion.setUserAgent(credenciales.agent());
        sesion.setUltimaActividad(LocalDateTime.now());
        sesionRepository.save(sesion);
        return new LoginResponse(
                        tokenGenerado.tokenAcceso(),
                        "Bearer",
                        tokenGenerado.fechaExpiracion(),
                        new UsuarioTokenResponse(
                                usuario.getId(),
                                usuario.getNombre(),
                                usuario.getApellido(),
                                new RolResponse(usuario.getRol().getNombre()),
                                usuario.getRol().getModulos()));
    }

    // cerrar sesion
    public void cerrarSesion(String jti) {
        Sesion sesion = sesionRepository.findByJti(jti).orElseThrow();
        sesion.setRevocado(true);
        sesionRepository.save(sesion);
    }

    // validad token
    @Transactional(readOnly = true)
    public SesionAutenticada validarToken(String token) {
        Claims payloadToken;
        UUID idUsuario;
        try {
            payloadToken = jwtService.obtenerPayloadToken(token);
            idUsuario = UUID.fromString(payloadToken.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            throw new BadCredentialsException(
                    "Token Invalido",
                    e);
        }
        Sesion sesion = sesionRepository.findByJti(payloadToken.getId()).orElseThrow(() -> new BadCredentialsException(
                "Token invalido"));
        if (Boolean.TRUE.equals(sesion.getRevocado()) ||
                !sesion.getUsuario().getId().equals(idUsuario) ||
                !sesion.getUsuario().getEstado()) {
            throw new BadCredentialsException(
                    "Token invalido");
        }

        List<GrantedAuthority> autoridades = sesion.getUsuario()
                .getRol()
                .getModulos()
                .stream()
                .<GrantedAuthority>map(modulo -> new SimpleGrantedAuthority(modulo.getCodigo()))
                .toList();

        return new SesionAutenticada(idUsuario, payloadToken.getId(), autoridades);
    }
}
