package com.bastard.isnotfound.service.auditoria;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada;
import com.bastard.isnotfound.model.auditoria.AuditoriaEvento;
import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.auditoria.AuditoriaEventoRepository;
import com.bastard.isnotfound.repository.seguridad.SesionRepository;
import com.bastard.isnotfound.service.seguridad.AuthService;

@SpringBootTest
@ActiveProfiles("test-h2")
class AuditoriaServiceIntegracionTest {

    @Autowired
    private AuditoriaService auditoriaService;

    @Autowired
    private AuditoriaEventoRepository auditoriaEventoRepository;

    @Autowired
    private SesionRepository sesionRepository;

    @Autowired
    private AuthService authService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Value("${inicial.admin.correo}")
    private String correo;

    @Value("${inicial.admin.password}")
    private String password;

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void debeRegistrarUsuarioYSesionAutenticados() {

        SesionAutenticada principal = autenticar();
        String entidadId = UUID.randomUUID().toString();

        AuditoriaEvento evento = registrarEventoPrueba(entidadId);

        transactionTemplate.executeWithoutResult(status -> {

            AuditoriaEvento guardado = auditoriaEventoRepository
                    .findById(evento.getIdAuditoria())
                    .orElseThrow();

            assertEquals(
                    principal.idUsuario(),
                    guardado.getUsuario().getId()
            );

            assertEquals(
                    principal.jti(),
                    guardado.getSesion().getJti()
            );

            assertEquals("PRODUCTOS", guardado.getModulo());
            assertEquals("REGISTRAR", guardado.getAccion());
            assertEquals(entidadId, guardado.getEntidadId());
            assertNotNull(guardado.getFecha());
        });
    }

    @Test
    void debeRechazarEventoSinAutenticacion() {

        SecurityContextHolder.clearContext();

        String entidadId = UUID.randomUUID().toString();

        assertThrows(
                AuthenticationCredentialsNotFoundException.class,
                () -> registrarEventoPrueba(entidadId)
        );

        assertTrue(auditoriaEventoRepository
                .findByEntidadAndEntidadIdOrderByFechaDesc(
                        "Producto", entidadId)
                .isEmpty());
    }

    @Test
    void debeRechazarSesionDeOtroUsuario() {

        SesionAutenticada principal = autenticar();
        String entidadId = UUID.randomUUID().toString();

        assertThrows(IllegalStateException.class, () ->
            transactionTemplate.executeWithoutResult(status -> {

                Sesion sesion = sesionRepository
                        .findByJti(principal.jti())
                        .orElseThrow();

                Usuario otroUsuario = new Usuario();
                otroUsuario.setId(UUID.randomUUID());

                auditoriaService.registrarEvento(
                        otroUsuario,
                        sesion,
                        "PRODUCTOS",
                        "REGISTRAR",
                        "Producto",
                        entidadId,
                        "Evento de prueba"
                );
            })
        );

        assertTrue(auditoriaEventoRepository
                .findByEntidadAndEntidadIdOrderByFechaDesc(
                        "Producto", entidadId)
                .isEmpty());
    }

    @Test
    void debeRevertirAuditoriaSiLaTransaccionFalla() {

        autenticar();

        String entidadId = UUID.randomUUID().toString();

        transactionTemplate.executeWithoutResult(status -> {

            AuditoriaEvento evento = registrarEventoPrueba(entidadId);

            assertTrue(auditoriaEventoRepository
                    .existsById(evento.getIdAuditoria()));

            status.setRollbackOnly();
        });

        assertTrue(auditoriaEventoRepository
                .findByEntidadAndEntidadIdOrderByFechaDesc(
                        "Producto", entidadId)
                .isEmpty());
    }

    @Test
    void debeConservarAuditoriaDeLoginFallido() {

        String correoInexistente =
                UUID.randomUUID() + "@ejemplo.com";

        assertThrows(
                BadCredentialsException.class,
                () -> authService.iniciarSesion(
                        new InicioSesionRequest(
                                correoInexistente,
                                "password-incorrecto"
                        ),
                        "127.0.0.1",
                        "Prueba de auditoria"
                )
        );

        transactionTemplate.executeWithoutResult(status -> {

            var eventos = auditoriaEventoRepository
                    .findByEntidadAndEntidadIdOrderByFechaDesc(
                            "Auth", correoInexistente);

            assertEquals(1, eventos.size());

            AuditoriaEvento evento = eventos.get(0);

            assertEquals("LOGIN_FALLIDO", evento.getAccion());
            assertEquals("USUARIOS", evento.getModulo());
            assertNull(evento.getUsuario());
            assertNull(evento.getSesion());
            assertNotNull(evento.getFecha());
        });
    }

    private SesionAutenticada autenticar() {

        var login = authService.iniciarSesion(
                new InicioSesionRequest(correo, password),
                "127.0.0.1",
                "Prueba de auditoria"
        );

        SesionAutenticada principal =
                authService.validarToken(login.tokenAcceso());

        var authentication =
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.autoridades()
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        return principal;
    }

    private AuditoriaEvento registrarEventoPrueba(String entidadId) {

        return auditoriaService.registrarEvento(
                "PRODUCTOS",
                "REGISTRAR",
                "Producto",
                entidadId,
                "Evento de prueba"
        );
    }
}