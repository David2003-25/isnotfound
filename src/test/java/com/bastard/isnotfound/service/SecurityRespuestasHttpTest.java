package com.bastard.isnotfound.service;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada;
import com.bastard.isnotfound.service.seguridad.AuthService;
import com.bastard.isnotfound.service.seguridad.UsuarioService;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test-h2")
@AutoConfigureMockMvc
class SecurityRespuestasHttpTest {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private AuthService authService;

        @MockitoBean
        private UsuarioService usuarioService;

        @Test
        void debeResponder401SinToken() throws Exception {

                mockMvc.perform(get("/api/usuario/listarTodo"))
                                .andExpect(status().isUnauthorized())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_JSON))
                                .andExpect(jsonPath("$.status").value(401))
                                .andExpect(jsonPath("$.message")
                                                .value("No autenticado"));

                verifyNoInteractions(authService);
        }

        @Test
        void debeResponder401ConTokenInvalido() throws Exception {

                when(authService.validarToken("token-invalido"))
                                .thenThrow(
                                                new BadCredentialsException("Token inválido"));

                mockMvc.perform(
                                get("/api/usuario/listarTodo")
                                                .header(
                                                                "Authorization",
                                                                "Bearer token-invalido"))
                                .andExpect(status().isUnauthorized())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_JSON))
                                .andExpect(jsonPath("$.status").value(401))
                                .andExpect(jsonPath("$.message")
                                                .value("No autenticado"));
        }

        @Test
        void debeResponder403SinModuloUsuarios() throws Exception {

                SesionAutenticada sesion = new SesionAutenticada(
                                UUID.randomUUID(),
                                UUID.randomUUID().toString(),
                                List.of(new SimpleGrantedAuthority("VENTAS")));

                when(authService.validarToken("token-ventas"))
                                .thenReturn(sesion);

                mockMvc.perform(
                                get("/api/usuario/listarTodo")
                                                .header(
                                                                "Authorization",
                                                                "Bearer token-ventas"))
                                .andExpect(status().isForbidden())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_JSON))
                                .andExpect(jsonPath("$.status").value(403))
                                .andExpect(jsonPath("$.message")
                                                .value("Acceso denegado"));

                verify(usuarioService, never()).listarTodos();
        }

        @Test
        void debePermitirUsuarioConModuloUsuarios() throws Exception {

                SesionAutenticada sesion = new SesionAutenticada(
                                UUID.randomUUID(),
                                UUID.randomUUID().toString(),
                                List.of(new SimpleGrantedAuthority("USUARIOS")));

                when(authService.validarToken("token-usuarios"))
                                .thenReturn(sesion);

                when(usuarioService.listarTodos())
                                .thenReturn(List.of());

                mockMvc.perform(
                                get("/api/usuario/listarTodo")
                                                .header(
                                                                "Authorization",
                                                                "Bearer token-usuarios"))
                                .andExpect(status().isOk());

                verify(usuarioService).listarTodos();
        }
}
