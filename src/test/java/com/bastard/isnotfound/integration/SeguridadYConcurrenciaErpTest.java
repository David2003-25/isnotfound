package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.dto.catalogo.request.CrearCategoriaRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearProductoRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearUnidadMedidaRequest;
import com.bastard.isnotfound.dto.inventario.request.CrearAlmacenRequest;
import com.bastard.isnotfound.dto.inventario.request.RegistrarAjusteInventarioRequest;
import com.bastard.isnotfound.dto.notificaciones.request.EmitirNotificacionRequest;
import com.bastard.isnotfound.dto.seguridad.request.ActualizarPasswordRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearRolRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.enums.TipoDocumento;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.empresa.SerieService;
import com.bastard.isnotfound.service.inventario.InventarioService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import com.bastard.isnotfound.model.enums.TipoAfectacionIgv;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.test.context.ActiveProfiles("test-h2")
class SeguridadYConcurrenciaErpTest {

        @Autowired
        private MockMvc mockMvc;

        private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

        @Autowired
        private SucursalRepository sucursalRepository;

        @Autowired
        private ModuloRepository moduloRepository;

        @Autowired
        private UsuarioRepository usuarioRepository;

        @Autowired
        private SerieRepository serieRepository;

        @Autowired
        private SerieService serieService;

        @Autowired
        private ProductoRepository productoRepository;

        @Autowired
        private InventarioService inventarioService;
        @Autowired
        private com.bastard.isnotfound.repository.inventario.ProductoSucursalRepository productoSucursalRepository;
        @Autowired
        private com.bastard.isnotfound.service.seguridad.AuthService authService;

        private void autenticarHilo(com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada principal) {
                org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                                                principal, null, principal.autoridades()));
        }

        @Autowired
        private TransactionTemplate transactionTemplate;

        @Value("${inicial.admin.correo}")
        private String adminCorreo;

        @Value("${inicial.admin.password}")
        private String adminPassword;

        @Test
        void debeProtegerUltimoAdminRevocarSesionYAislarNotificaciones() throws Exception {
                String adminToken = login(adminCorreo, adminPassword);
                UUID adminId = usuarioRepository.findByCorreo(adminCorreo).orElseThrow().getId();

                // No puede desactivar al último administrador activo
                mockMvc.perform(patch("/api/usuario/desactivar/" + adminId)
                                .header("Authorization", "Bearer " + adminToken))
                                .andExpect(status().isBadRequest());

                // Crear rol solo con VENTAS y NOTIFICACIONES
                UUID modVentas = moduloRepository.findByCodigo("VENTAS").orElseThrow().getId();
                UUID modNotif = moduloRepository.findByCodigo("NOTIFICACIONES").orElseThrow().getId();

                String rolRes = mockMvc.perform(post("/api/rol/registrar")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                new CrearRolRequest("VendedorSec", Set.of(modVentas, modNotif)))))
                                .andExpect(status().isCreated())
                                .andReturn().getResponse().getContentAsString();
                UUID rolId = UUID.fromString(objectMapper.readTree(rolRes).get("id").asText());

                UUID sucursalId = sucursalRepository.findAll().get(0).getId();
                String userCorreo = "vendedor.sec." + UUID.randomUUID().toString().substring(0, 6) + "@test.com";
                String userRes = mockMvc.perform(post("/api/usuario/registrar")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new CrearUsuarioRequest(
                                                sucursalId, "Vendedor", "Prueba", userCorreo, "ClaveSegura123!",
                                                rolId))))
                                .andExpect(status().isCreated())
                                .andReturn().getResponse().getContentAsString();
                UUID userId = UUID.fromString(objectMapper.readTree(userRes).get("id").asText());

                String userToken = login(userCorreo, "ClaveSegura123!");

                // Vendedor tiene acceso a VENTAS, pero recibe 403 en USUARIOS y COMPRAS
                mockMvc.perform(get("/api/venta/listarTodo").header("Authorization", "Bearer " + userToken))
                                .andExpect(status().isOk());
                mockMvc.perform(get("/api/usuario/listarTodo").header("Authorization", "Bearer " + userToken))
                                .andExpect(status().isForbidden());
                mockMvc.perform(get("/api/compra/listarTodo").header("Authorization", "Bearer " + userToken))
                                .andExpect(status().isForbidden());

                // Notificación para el vendedor NO puede ser marcada como leída por el admin
                mockMvc.perform(post("/api/notificaciones/emitir")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new EmitirNotificacionRequest(
                                                "Aviso Privado", "Solo vendedor", "IN", List.of(userId)))))
                                .andExpect(status().isNoContent());

                JsonNode userNotifs = objectMapper.readTree(mockMvc.perform(get("/api/notificaciones/misNotificaciones")
                                .header("Authorization", "Bearer " + userToken))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString());
                UUID userNotifId = UUID.fromString(userNotifs.get(0).get("id").asText());

                mockMvc.perform(patch("/api/notificaciones/marcarLeida/" + userNotifId)
                                .header("Authorization", "Bearer " + adminToken))
                                .andExpect(status().isNotFound());

                // Cambiar contraseña revoca todas las sesiones activas del usuario
                mockMvc.perform(patch("/api/usuario/cambiarContrasena/" + userId)
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper
                                                .writeValueAsString(new ActualizarPasswordRequest("NuevaClave456!"))))
                                .andExpect(status().isNoContent());

                mockMvc.perform(get("/api/venta/listarTodo").header("Authorization", "Bearer " + userToken))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void debeGarantizarCorrelativosUnicosYReservaConcurrenteSegura() throws Exception {
                UUID sucursalId = sucursalRepository.findAll().get(0).getId();
                UUID serieVentaId = serieRepository
                                .findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursalId, TipoDocumento.VENTA.name())
                                .stream().findFirst().orElseThrow().getId();

                var principal = authService.validarToken(login(adminCorreo, adminPassword));
                // 10 hilos solicitando correlativo simultáneamente
                int threads = 10;
                ExecutorService pool = Executors.newFixedThreadPool(threads);
                CountDownLatch startLatch = new CountDownLatch(1);
                List<Future<Long>> futures = new ArrayList<>();

                for (int i = 0; i < threads; i++) {
                        futures.add(pool.submit(() -> {
                                startLatch.await();
                                autenticarHilo(principal);
                                try {
                                        return transactionTemplate.execute(
                                                        status -> serieService.generarSiguienteCorrelativo(serieVentaId,
                                                                        TipoDocumento.VENTA.name(), sucursalId));
                                } finally {
                                        org.springframework.security.core.context.SecurityContextHolder.clearContext();
                                }
                        }));
                }
                startLatch.countDown();

                Set<Long> correlativos = new HashSet<>();
                for (Future<Long> f : futures) {
                        correlativos.add(f.get(15, TimeUnit.SECONDS));
                }
                pool.shutdown();
                assertThat(correlativos).hasSize(threads);

                // Concurrencia de reserva de stock: 5 unidades físicas, 2 hilos intentan
                // reservar 4 cada uno
                String adminToken = login(adminCorreo, adminPassword);
                mockMvc.perform(post("/api/almacen/registrar")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new CrearAlmacenRequest(
                                                sucursalId, null, "ALMCONC1", "Av. Conc 1", "150101", "Lima", "Lima",
                                                "Lima"))))
                                .andExpect(status().isNoContent());

                JsonNode alms = objectMapper.readTree(mockMvc.perform(get("/api/almacen/listarActivos")
                                .header("Authorization", "Bearer " + adminToken))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
                UUID almId = null;
                for (JsonNode n : alms) {
                        if ("ALMCONC1".equals(n.get("codigo").asText()))
                                almId = UUID.fromString(n.get("id").asText());
                }
                assertThat(almId).isNotNull();

                mockMvc.perform(post("/api/categoria/registrar")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new CrearCategoriaRequest("CatConc", "Conc"))))
                                .andExpect(status().isNoContent());
                JsonNode cats = objectMapper.readTree(mockMvc.perform(get("/api/categoria/listarActivas")
                                .header("Authorization", "Bearer " + adminToken))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
                int catId = -1;
                for (JsonNode n : cats) {
                        if ("CatConc".equals(n.get("nombre").asText()))
                                catId = n.get("id").asInt();
                }
                assertThat(catId).isPositive();

                String umJson = mockMvc.perform(post("/api/unidad-medida/registrar")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                new CrearUnidadMedidaRequest("Unidad Conc", "UNC"))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                int umId = objectMapper.readTree(umJson).get("id").asInt();

                String prodJson = mockMvc.perform(post("/api/producto/registrar")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new CrearProductoRequest(
                                                catId,
                                                umId,
                                                "Prod Conc",
                                                "CON00001",
                                                new BigDecimal("1.000"),
                                                new BigDecimal("100.0000"),
                                                TipoAfectacionIgv.GRAVADO,
                                                new BigDecimal("1.000")))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                UUID prodId = UUID.fromString(objectMapper.readTree(prodJson).get("id").asText());

                mockMvc.perform(post("/api/inventario/ajuste")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new RegistrarAjusteInventarioRequest(
                                                almId, prodId, "EN", new BigDecimal("5.000"), "Carga inicial",
                                                "Stock inicial"))))
                                .andExpect(status().isCreated());

                ExecutorService poolReserva = Executors.newFixedThreadPool(2);
                CountDownLatch latchReserva = new CountDownLatch(1);
                Callable<Boolean> tareaReserva = () -> {
                        latchReserva.await();
                        autenticarHilo(principal);
                        try {
                                transactionTemplate.executeWithoutResult(status -> {
                                        Producto p = productoRepository.findByIdForUpdate(prodId).orElseThrow();
                                        inventarioService.reservarVenta(p, new BigDecimal("4.000"));
                                });
                                return true;
                        } catch (com.bastard.isnotfound.exception.ReglaNegocioException ex) {
                                return false;
                        } finally {
                                org.springframework.security.core.context.SecurityContextHolder.clearContext();
                        }
                };

                Future<Boolean> r1 = poolReserva.submit(tareaReserva);
                Future<Boolean> r2 = poolReserva.submit(tareaReserva);
                latchReserva.countDown();

                int exitos = (r1.get(15, TimeUnit.SECONDS) ? 1 : 0) + (r2.get(15, TimeUnit.SECONDS) ? 1 : 0);
                poolReserva.shutdown();

                assertThat(exitos).isEqualTo(1);
                var pFinal = productoSucursalRepository.findByProductoIdAndSucursalId(prodId, sucursalId).orElseThrow();
                assertThat(pFinal.getStockReservado()).isEqualByComparingTo("4.000");
        }

        private String login(String correo, String password) throws Exception {
                String res = mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new InicioSesionRequest(correo, password))))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString();
                return objectMapper.readTree(res).get("tokenAcceso").asText();
        }
}
