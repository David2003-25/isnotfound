
package com.bastard.isnotfound.service;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;

import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import com.bastard.isnotfound.controller.seguridad.UsuarioController;
import com.bastard.isnotfound.service.seguridad.UsuarioService;

@SpringJUnitConfig(UsuarioControllerHttpSecurityTest.TestConfig.class)
@WebAppConfiguration
class UsuarioControllerHttpSecurityTest {

    @Autowired
    private WebApplicationContext contexto;

    @Autowired
    private UsuarioService usuarioService;

    @Test
    void debeDevolver403SinAutoridadUsuarios() throws Exception {

        MockMvc mockMvc = MockMvcBuilders
                .webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();

        mockMvc.perform(
                get("/api/usuario/listarTodo")
                        .with(user("vendedor").authorities(
                                new SimpleGrantedAuthority("VENTAS"))))
                .andExpect(status().isForbidden());

        verify(usuarioService, never()).listarTodos();
    }

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @EnableMethodSecurity
    static class TestConfig {

        @Bean
        UsuarioService usuarioService() {
            return mock(UsuarioService.class);
        }

        @Bean
        UsuarioController usuarioController(
                UsuarioService service) {

            return new UsuarioController(service);
        }

        @Bean
        SecurityFilterChain securityFilterChain(
                HttpSecurity http) throws Exception {

            http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated());

            return http.build();
        }
    }

    @Test
    void debePermitirAccesoConAutoridadUsuarios() throws Exception {

        when(usuarioService.listarTodos())
                .thenReturn(java.util.List.of());

        MockMvc mockMvc = MockMvcBuilders
                .webAppContextSetup(contexto)
                .apply(springSecurity())
                .build();

        mockMvc.perform(
                get("/api/usuario/listarTodo")
                        .with(user("administrador").authorities(
                                new SimpleGrantedAuthority("USUARIOS"))))
                .andExpect(status().isOk());

        verify(usuarioService).listarTodos();
    }
}
