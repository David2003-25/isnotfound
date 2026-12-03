package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Deliberadamente sin @Transactional: la serialización debe funcionar fuera del service.
class PostgreSqlConsultasRestErpTest extends PostgresTestBase {
    @Autowired private MockMvc mvc;
    @Value("${inicial.admin.correo}") private String correo;
    @Value("${inicial.admin.password}") private String password;
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();
    private String auth;

    @BeforeEach
    void login() throws Exception {
        var res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new InicioSesionRequest(correo, password))))
                .andExpect(status().isOk()).andReturn();
        auth = "Bearer " + json.readTree(res.getResponse().getContentAsString()).get("tokenAcceso").asText();
    }

    @Test
    void rolesSerializanModulosFueraDeTransaccion() throws Exception {
        var res = mvc.perform(get("/api/rol/listarTodo").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].modulos").isArray()).andReturn();
        var id = json.readTree(res.getResponse().getContentAsString()).get(0).get("id").asText();
        mvc.perform(get("/api/rol/buscar/{id}", id).header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.modulos").isArray());
    }

    @Test
    void kardexAceptaFiltrosOpcionalesEnPostgres() throws Exception {
        String url = "/api/inventario/kardex";
        mvc.perform(get(url).header("Authorization", auth)).andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get(url).header("Authorization", auth).param("desde", "2026-01-01T00:00:00"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get(url).header("Authorization", auth).param("hasta", "2026-12-31T23:59:59"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get(url).header("Authorization", auth).param("desde", "2026-01-01T00:00:00")
                .param("hasta", "2026-12-31T23:59:59").param("tipo", "EN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(get(url).header("Authorization", auth).param("productoId", UUID.randomUUID().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }
}
