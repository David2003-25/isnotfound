package com.bastard.isnotfound.service;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.bastard.isnotfound.service.seguridad.AuthService;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test-h2")
@AutoConfigureMockMvc
class CorsSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @Test
    void debePermitirPreflightDesdeOrigenAutorizado()
            throws Exception {

        mockMvc.perform(
                options("/api/usuario/listarTodo")
                        .header("Origin", "http://localhost:5173")
                        .header(
                                "Access-Control-Request-Method",
                                "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "http://localhost:5173"));

        verifyNoInteractions(authService);
    }

    @Test
    void debeRechazarPreflightDesdeOrigenNoAutorizado()
            throws Exception {

        mockMvc.perform(
                options("/api/usuario/listarTodo")
                        .header("Origin", "http://localhost:3000")
                        .header(
                                "Access-Control-Request-Method",
                                "GET"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(authService);
    }

    @Test
    void debePermitirHeaderAuthorizationEnPreflight()
            throws Exception {

        mockMvc.perform(
                options("/api/usuario/listarTodo")
                        .header("Origin", "http://localhost:5173")
                        .header(
                                "Access-Control-Request-Method",
                                "GET")
                        .header(
                                "Access-Control-Request-Headers",
                                "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "http://localhost:5173"))
                .andExpect(header().string(
                        "Access-Control-Allow-Headers",
                        "Authorization"));

        verifyNoInteractions(authService);
    }

    @Test
    void debeExigirJwtAunqueOrigenEsteAutorizado()
            throws Exception {

        mockMvc.perform(
                get("/api/usuario/listarTodo")
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "http://localhost:5173"))
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(authService);
    }
}
