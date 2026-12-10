package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.repository.seguridad.SesionRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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

import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class AuthService {
    private final SesionRepository sesionRepository;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final AuditoriaService auditoriaService;

    public AuthService(SesionRepository sesionRepository, PasswordEncoder passwordEncoder,
                       UsuarioRepository usuarioRepository, JwtService jwtService) {
        this(sesionRepository, passwordEncoder, usuarioRepository, jwtService, null);
    }

    @Autowired
    public AuthService(SesionRepository sesionRepository, PasswordEncoder passwordEncoder,
                       UsuarioRepository usuarioRepository, JwtService jwtService,
                       AuditoriaService auditoriaService) {
        this.sesionRepository = sesionRepository;
        this.passwordEncoder = passwordEncoder;
        this.usuarioRepository = usuarioRepository;
        this.jwtService = jwtService;
        this.auditoriaService = auditoriaService;
    }

    @Transactional
    public LoginResponse iniciarSesion(InicioSesionRequest credenciales, String ip, String userAgent) {
        String correoNorm = credenciales.correo().trim().toLowerCase();
        // Mantener la cuenta estable hasta que se registre la sesión, incluso si se revocan sesiones en paralelo.
        Usuario usuario = usuarioRepository.findByCorreoParaIniciarSesion(correoNorm).orElse(null);
        if (usuario == null) {
            if (auditoriaService != null) {
                auditoriaService.registrarFalloAutenticacion(null, "USUARIOS", "LOGIN_FALLIDO", "Auth", correoNorm,
                        "Intento de login con correo inexistente desde IP " + ip);
            }
            throw new BadCredentialsException("Credenciales incorrectas");
        }

        if (!Boolean.TRUE.equals(usuario.getEstado()) ||
                (usuario.getSucursal() != null && !Boolean.TRUE.equals(usuario.getSucursal().getEstado()))) {
            if (auditoriaService != null) {
                auditoriaService.registrarFalloAutenticacion(usuario, "USUARIOS", "LOGIN_FALLIDO", "Usuario",
                        usuario.getId().toString(), "Intento de login con usuario o sucursal inactiva");
            }
            throw new DisabledException("Credenciales Incorrectas");
        }
        if (!passwordEncoder.matches(
                credenciales.passwordPlano(),
                usuario.getPasswordHash())) {
            if (auditoriaService != null) {
                auditoriaService.registrarFalloAutenticacion(usuario, "USUARIOS", "LOGIN_FALLIDO", "Usuario",
                        usuario.getId().toString(), "Contraseña incorrecta desde IP " + ip);
            }
            throw new BadCredentialsException("Credenciales Incorrectas");
        }
        TokenGenerado tokenGenerado = jwtService.generarToken(usuario.getId());
        Sesion sesion = new Sesion();
        sesion.setUsuario(usuario);
        sesion.setJti(tokenGenerado.jti());
        sesion.setFechaInicio(Instant.now().truncatedTo(ChronoUnit.SECONDS));
        sesion.setFechaVencimiento(tokenGenerado.fechaExpiracion());
        sesion.setIp(ip);
        sesion.setUserAgent(userAgent);
        sesionRepository.save(sesion);

        if (auditoriaService != null) {
            auditoriaService.registrarEvento(usuario, sesion, "USUARIOS", "LOGIN", "Sesion",
                    sesion.getId().toString(), "Inicio de sesión exitoso desde IP " + ip);
        }

        return new LoginResponse(
                tokenGenerado.tokenAcceso(),
                "Bearer",
                tokenGenerado.fechaExpiracion(),
                new UsuarioTokenResponse(
                        usuario.getId(),
                        usuario.getNombre(),
                        usuario.getApellido(),
                        usuario.getSucursal().getId(),
                        usuario.getSucursal().getNombre(),
                        new RolResponse(usuario.getRol().getNombre()),
                        new java.util.HashSet<>(usuario.getRol().getModulos())));
    }

    @Transactional(readOnly = true)
    public UsuarioTokenResponse obtenerUsuarioActual(UUID usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BadCredentialsException("Usuario no encontrado"));
        return new UsuarioTokenResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getSucursal().getId(),
                usuario.getSucursal().getNombre(),
                new RolResponse(usuario.getRol().getNombre()),
                new java.util.HashSet<>(usuario.getRol().getModulos()));
    }

    @Transactional
    public void cerrarSesion(String jti) {
        Sesion sesion = sesionRepository.findByJti(jti).orElseThrow();
        if (!Boolean.TRUE.equals(sesion.getRevocado())) {
            sesion.setRevocado(true);
            sesionRepository.save(sesion);
            if (auditoriaService != null) {
                auditoriaService.registrarEvento(sesion.getUsuario(), sesion, "USUARIOS", "LOGOUT", "Sesion",
                        sesion.getId().toString(), "Cierre de sesión");
            }
        }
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
        if (Boolean.TRUE.equals(sesion.getRevocado())
                || (sesion.getFechaVencimiento() != null && !sesion.getFechaVencimiento().isAfter(Instant.now()))
                || !sesion.getUsuario().getId().equals(idUsuario)
                || !Boolean.TRUE.equals(sesion.getUsuario().getEstado())
                || (sesion.getUsuario().getSucursal() != null && !Boolean.TRUE.equals(sesion.getUsuario().getSucursal().getEstado()))) {
            throw new BadCredentialsException("Token invalido");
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
