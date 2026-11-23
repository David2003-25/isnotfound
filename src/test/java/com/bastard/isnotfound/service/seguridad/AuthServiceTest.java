package com.bastard.isnotfound.service.seguridad;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada;
import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.seguridad.SesionRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

public class AuthServiceTest {

        @Test
        void debeValidarSesionActiva() {

                UUID idUsuario = UUID.randomUUID();
                String jti = UUID.randomUUID().toString();
                String token = "token-de-prueba";

                SesionRepository sesionRepository = mock(SesionRepository.class);

                UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);

                PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

                JwtService jwtService = mock(JwtService.class);

                Claims claims = mock(Claims.class);

                when(claims.getSubject())
                                .thenReturn(idUsuario.toString());

                when(claims.getId())
                                .thenReturn(jti);

                when(jwtService.obtenerPayloadToken(token))
                                .thenReturn(claims);

                Usuario usuario = mock(Usuario.class);

                Rol rol = mock(Rol.class);
                Modulo modulo = mock(Modulo.class);

                when(modulo.getCodigo()).thenReturn("VENTAS");

                when(rol.getModulos())
                                .thenReturn(Set.of(modulo));

                when(usuario.getRol())
                                .thenReturn(rol);

                when(usuario.getId()).thenReturn(idUsuario);
                when(usuario.getEstado()).thenReturn(true);

                Sesion sesion = mock(Sesion.class);

                when(sesion.getUsuario()).thenReturn(usuario);
                when(sesion.getRevocado()).thenReturn(false);

                when(sesionRepository.findByJti(jti))
                                .thenReturn(Optional.of(sesion));

                // 5. Creamos el servicio
                AuthService authService = new AuthService(
                                sesionRepository,
                                passwordEncoder,
                                usuarioRepository,
                                jwtService);

                // 6. Ejecutamos el método
                SesionAutenticada resultado = authService.validarToken(token);

                // 7. Comprobamos el resultado
                assertEquals(idUsuario, resultado.idUsuario());
                assertEquals(jti, resultado.jti());
                assertTrue(
                                resultado.autoridades().stream()
                                                .anyMatch(autoridad -> autoridad.getAuthority().equals("VENTAS")));
        }

        @Test
        void debeRechazarSesionRevocada() {

                UUID idUsuario = UUID.randomUUID();
                String jti = UUID.randomUUID().toString();
                String token = "token-de-prueba";

                SesionRepository sesionRepository = mock(SesionRepository.class);

                UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);

                PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

                JwtService jwtService = mock(JwtService.class);

                Claims claims = mock(Claims.class);

                when(claims.getSubject())
                                .thenReturn(idUsuario.toString());

                when(claims.getId())
                                .thenReturn(jti);

                when(jwtService.obtenerPayloadToken(token))
                                .thenReturn(claims);

                Sesion sesion = mock(Sesion.class);

                // Simulamos una sesión revocada
                when(sesion.getRevocado())
                                .thenReturn(true);

                when(sesionRepository.findByJti(jti))
                                .thenReturn(Optional.of(sesion));

                AuthService authService = new AuthService(
                                sesionRepository,
                                passwordEncoder,
                                usuarioRepository,
                                jwtService);

                assertThrows(
                                BadCredentialsException.class,
                                () -> authService.validarToken(token));
        }

        @Test
        void debeRechazarSesionInexistente() {

                UUID idUsuario = UUID.randomUUID();
                String jti = UUID.randomUUID().toString();
                String token = "token-de-prueba";

                SesionRepository sesionRepository = mock(SesionRepository.class);

                UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);

                PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

                JwtService jwtService = mock(JwtService.class);

                Claims claims = mock(Claims.class);

                when(claims.getSubject())
                                .thenReturn(idUsuario.toString());

                when(claims.getId())
                                .thenReturn(jti);

                when(jwtService.obtenerPayloadToken(token))
                                .thenReturn(claims);

                // Simulamos que no existe la sesión
                when(sesionRepository.findByJti(jti))
                                .thenReturn(Optional.empty());

                AuthService authService = new AuthService(
                                sesionRepository,
                                passwordEncoder,
                                usuarioRepository,
                                jwtService);

                assertThrows(
                                BadCredentialsException.class,
                                () -> authService.validarToken(token));
        }

        @Test
        void debeRechazarSesionDeOtroUsuario() {

                UUID idUsuarioToken = UUID.randomUUID();
                UUID idUsuarioSesion = UUID.randomUUID();

                String jti = UUID.randomUUID().toString();
                String token = "token-de-prueba";

                SesionRepository sesionRepository = mock(SesionRepository.class);

                UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);

                PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

                JwtService jwtService = mock(JwtService.class);

                Claims claims = mock(Claims.class);

                when(claims.getSubject())
                                .thenReturn(idUsuarioToken.toString());

                when(claims.getId())
                                .thenReturn(jti);

                when(jwtService.obtenerPayloadToken(token))
                                .thenReturn(claims);

                Usuario usuario = mock(Usuario.class);

                // La sesión pertenece a otro usuario
                when(usuario.getId())
                                .thenReturn(idUsuarioSesion);

                Sesion sesion = mock(Sesion.class);

                when(sesion.getUsuario())
                                .thenReturn(usuario);

                when(sesionRepository.findByJti(jti))
                                .thenReturn(Optional.of(sesion));

                AuthService authService = new AuthService(
                                sesionRepository,
                                passwordEncoder,
                                usuarioRepository,
                                jwtService);

                assertThrows(
                                BadCredentialsException.class,
                                () -> authService.validarToken(token));
        }

        @Test
        void debeRechazarUsuarioDesactivado() {

                UUID idUsuario = UUID.randomUUID();
                String jti = UUID.randomUUID().toString();
                String token = "token-de-prueba";

                SesionRepository sesionRepository = mock(SesionRepository.class);

                UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);

                PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

                JwtService jwtService = mock(JwtService.class);

                Claims claims = mock(Claims.class);

                when(claims.getSubject())
                                .thenReturn(idUsuario.toString());

                when(claims.getId())
                                .thenReturn(jti);

                when(jwtService.obtenerPayloadToken(token))
                                .thenReturn(claims);

                Usuario usuario = mock(Usuario.class);

                when(usuario.getId())
                                .thenReturn(idUsuario);

                // Simulamos que el usuario está desactivado
                when(usuario.getEstado())
                                .thenReturn(false);

                Sesion sesion = mock(Sesion.class);

                when(sesion.getUsuario())
                                .thenReturn(usuario);

                when(sesion.getRevocado())
                                .thenReturn(false);

                when(sesionRepository.findByJti(jti))
                                .thenReturn(Optional.of(sesion));

                AuthService authService = new AuthService(
                                sesionRepository,
                                passwordEncoder,
                                usuarioRepository,
                                jwtService);

                assertThrows(
                                BadCredentialsException.class,
                                () -> authService.validarToken(token));
        }

        @Test
        void debeRechazarJwtInvalido() {

                String token = "token-invalido";

                SesionRepository sesionRepository = mock(SesionRepository.class);

                UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);

                PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

                JwtService jwtService = mock(JwtService.class);

                // Simulamos que JwtService rechaza el JWT
                when(jwtService.obtenerPayloadToken(token))
                                .thenThrow(new JwtException("Firma inválida"));

                AuthService authService = new AuthService(
                                sesionRepository,
                                passwordEncoder,
                                usuarioRepository,
                                jwtService);

                assertThrows(
                                BadCredentialsException.class,
                                () -> authService.validarToken(token));

                // No debe consultar sesiones si el JWT es inválido
                verifyNoInteractions(sesionRepository);
        }

        @Test
        void debeRechazarUuidInvalido() {

                String token = "token-de-prueba";

                SesionRepository sesionRepository = mock(SesionRepository.class);

                UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);

                PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

                JwtService jwtService = mock(JwtService.class);

                Claims claims = mock(Claims.class);

                // Simulamos un subject que no es un UUID válido
                when(claims.getSubject())
                                .thenReturn("usuario123");

                when(jwtService.obtenerPayloadToken(token))
                                .thenReturn(claims);

                AuthService authService = new AuthService(
                                sesionRepository,
                                passwordEncoder,
                                usuarioRepository,
                                jwtService);

                assertThrows(
                                BadCredentialsException.class,
                                () -> authService.validarToken(token));

                verifyNoInteractions(sesionRepository);
        }
}
