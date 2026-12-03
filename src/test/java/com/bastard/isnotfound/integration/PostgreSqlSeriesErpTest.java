package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Map;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PostgreSqlSeriesErpTest extends PostgresTestBase {
    @Autowired MockMvc mvc;
    @Autowired SerieRepository series;
    @Autowired JdbcTemplate jdbc;
    @Value("${inicial.admin.correo}") String correo;
    @Value("${inicial.admin.password}") String password;
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();
    private String auth;
    private UUID sucursal;
    @BeforeEach void login() throws Exception {
        var res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new InicioSesionRequest(correo,password))))
                .andExpect(status().isOk()).andReturn();
        var body = json.readTree(res.getResponse().getContentAsString());
        auth = "Bearer " + body.get("tokenAcceso").asText();
        sucursal = UUID.fromString(body.get("usuario").get("sucursalId").asText());
    }
    private String codigo() { return "P" + UUID.randomUUID().toString().replace("-", "").substring(0,8).toUpperCase(); }
    private String solicitud(String codigo) throws Exception { return json.writeValueAsString(Map.of("tipoDocumento","PEDIDO","serie",codigo)); }

    @Test void configuracionYReemplazoConservanHistorial() throws Exception {
        var anterior = series.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursal,"PEDIDO").getFirst();
        var codigo = codigo();
        mvc.perform(post("/api/serie/registrar").header("Authorization",auth).contentType(MediaType.APPLICATION_JSON).content(solicitud(codigo)))
                .andExpect(status().isConflict());
        UUID nueva = null;
        try {
            var res = mvc.perform(post("/api/serie/sustituir/{id}",anterior.getId()).header("Authorization",auth).contentType(MediaType.APPLICATION_JSON).content(solicitud(codigo)))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.ultimoCorrelativo").value(0)).andReturn();
            nueva = UUID.fromString(json.readTree(res.getResponse().getContentAsString()).get("id").asText());
            assertThat(series.findById(anterior.getId()).orElseThrow().getEstado()).isFalse();
            mvc.perform(patch("/api/serie/activar/{id}",anterior.getId()).header("Authorization",auth)).andExpect(status().isConflict());
            mvc.perform(post("/api/serie/sustituir/{id}",anterior.getId()).header("Authorization",auth).contentType(MediaType.APPLICATION_JSON).content(solicitud(codigo())))
                    .andExpect(status().isConflict());
            assertThat(series.findById(anterior.getId()).orElseThrow().getUltimoCorrelativo()).isEqualTo(anterior.getUltimoCorrelativo());
        } finally {
            if (nueva != null) mvc.perform(patch("/api/serie/desactivar/{id}",nueva).header("Authorization",auth)).andExpect(status().isNoContent());
            mvc.perform(patch("/api/serie/activar/{id}",anterior.getId()).header("Authorization",auth)).andExpect(status().isNoContent());
        }
    }
    @Test void sucursalNuevaNoTieneSeries() throws Exception {
        UUID empresa = jdbc.queryForObject("select empresa_id from dbo.sucursales where id=?", UUID.class,sucursal);
        String codigo = UUID.randomUUID().toString().substring(0,8);
        mvc.perform(post("/api/sucursal/registrar").header("Authorization",auth).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("empresaId",empresa,"codigoEstablecimiento",codigo,"nombre","Sucursal prueba series"))))
                .andExpect(status().isNoContent());
        UUID nueva = jdbc.queryForObject("select id from dbo.sucursales where empresa_id=? and codigo_establecimiento=?", UUID.class,empresa,codigo);
        try {
            assertThat(series.findBySucursalId(nueva)).isEmpty();
        } finally {
            // Limpieza exclusivamente de datos creados en el contenedor de pruebas.
            jdbc.update("delete from dbo.sucursales where id=?",nueva);
        }
    }
    @Test void registrosConcurrentesDejanUnaSolaSerieActiva() throws Exception {
        var anterior = series.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursal,"PEDIDO").getFirst();
        mvc.perform(patch("/api/serie/desactivar/{id}",anterior.getId()).header("Authorization",auth)).andExpect(status().isNoContent());
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var inicio = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.Callable<Integer> registrar = () -> {
                inicio.await();
                return mvc.perform(post("/api/serie/registrar").header("Authorization",auth).contentType(MediaType.APPLICATION_JSON).content(solicitud(codigo())))
                        .andReturn().getResponse().getStatus();
            };
            var a = pool.submit(registrar); var b = pool.submit(registrar); inicio.countDown();
            assertThat(java.util.List.of(a.get(30,java.util.concurrent.TimeUnit.SECONDS),b.get(30,java.util.concurrent.TimeUnit.SECONDS))).containsExactlyInAnyOrder(201,409);
            assertThat(series.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursal,"PEDIDO")).hasSize(1);
        } finally {
            pool.shutdownNow();
            for (var activa : series.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursal,"PEDIDO")) {
                if (!activa.getId().equals(anterior.getId())) mvc.perform(patch("/api/serie/desactivar/{id}",activa.getId()).header("Authorization",auth)).andExpect(status().isNoContent());
            }
            mvc.perform(patch("/api/serie/activar/{id}",anterior.getId()).header("Authorization",auth)).andExpect(status().isNoContent());
        }
    }
    @Test void indiceImpideDosSeriesActivasInclusoFueraDelServicio() {
        assertThatThrownBy(() -> jdbc.update("insert into dbo.series(id,sucursal_id,tipo_documento,serie,estado,ultimo_correlativo) values (?,?,?,?,true,0)", UUID.randomUUID(),sucursal,"PEDIDO",codigo()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
