package com.bastard.isnotfound.service.seguridad;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.bastard.isnotfound.controller.seguridad.UsuarioController;

@SpringJUnitConfig(UsuarioControllerSecurityTest.TestConfig.class)
class UsuarioControllerSecurityTest {

    @Autowired
    private UsuarioController usuarioController;

    @Autowired
    private UsuarioService usuarioService;

    @BeforeEach
    void prepararPrueba() {
        reset(usuarioService);
    }

    @Test
    @WithMockUser(authorities = "USUARIOS")
    void debePermitirAccesoConAutoridadUsuarios() {

        when(usuarioService.listarTodos())
            .thenReturn(List.of());

        var respuesta = usuarioController.listarUsuarios();

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());

        verify(usuarioService).listarTodos();
    }

    @Test
    @WithMockUser(authorities = "VENTAS")
    void debeDenegarAccesoSinAutoridadUsuarios() {

        assertThrows(
            AccessDeniedException.class,
            () -> usuarioController.listarUsuarios()
        );

        verify(usuarioService, never()).listarTodos();
    }

    @Configuration
    @EnableMethodSecurity
    static class TestConfig {

        @Bean
        UsuarioService usuarioService() {
            return mock(UsuarioService.class);
        }

        @Bean
        UsuarioController usuarioController(
                UsuarioService usuarioService) {

            return new UsuarioController(usuarioService);
        }
    }
}