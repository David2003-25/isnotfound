package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.dto.inventario.request.RegistrarAjusteInventarioRequest;
import com.bastard.isnotfound.dto.logistica.request.RegistrarTrasladoRequest;
import com.bastard.isnotfound.dto.seguridad.request.ActualizarUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.bastard.isnotfound.dto.ventas.request.CrearProformaRequest;
import com.bastard.isnotfound.dto.ventas.request.ItemProformaRequest;
import com.bastard.isnotfound.dto.ventas.request.ItemVentaRequest;
import com.bastard.isnotfound.dto.ventas.request.RegistrarVentaRequest;
import com.bastard.isnotfound.model.catalogo.*;
import com.bastard.isnotfound.model.empresa.*;
import com.bastard.isnotfound.model.enums.*;
import com.bastard.isnotfound.model.inventario.*;
import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.model.ventas.Cliente;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.inventario.ProductoSucursalRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import static com.bastard.isnotfound.integration.PdfErpTestSupport.textoPdf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests through the actual JWT filter and REST controllers.
 * Fixtures are deliberately inserted by test infrastructure, not via a
 * cross-branch API.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test-h2")
@Transactional
class AislamientoSucursalesErpTest {
        @Autowired
        private MockMvc mvc;
        @Autowired
        private EntityManager em;
        @Autowired
        private UsuarioRepository usuarios;
        @Autowired
        private SerieRepository series;
        @Autowired
        private ModuloRepository modulos;
        @Autowired
        private ProductoSucursalRepository productosSucursales;
        @Value("${inicial.admin.correo}")
        private String correo;
        @Value("${inicial.admin.password}")
        private String password;
        private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();
        private Usuario admin, usuarioB;
        private Sucursal a, b;
        private Almacen almacenA, almacenB;
        private Producto producto;
        private Cliente cliente;
        private Serie ventaA, facturaA, ventaB, facturaB;
        private String tokenA, tokenB;

        @BeforeEach
        void preparar() throws Exception {
                admin = usuarios.findByCorreo(correo).orElseThrow();
                a = admin.getSucursal();
                String sufijo = UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
                b = new Sucursal();
                b.setEmpresa(a.getEmpresa());
                b.setCodigoEstablecimiento("B" + sufijo);
                b.setNombre("Sucursal B prueba");
                em.persist(b);
                usuarioB = new Usuario();
                usuarioB.setSucursal(b);
                usuarioB.setRol(admin.getRol());
                usuarioB.setNombre("Usuario");
                usuarioB.setApellido("Sucursal B");
                usuarioB.setCorreo("b." + sufijo.toLowerCase(Locale.ROOT) + "@test.com");
                usuarioB.setPasswordHash(admin.getPasswordHash());
                em.persist(usuarioB);
                almacenA = almacen(a, "A" + sufijo);
                almacenB = almacen(b, "B" + sufijo);
                Categoria categoria = new Categoria();
                categoria.setNombre("Cat " + sufijo);
                em.persist(categoria);
                UnidadMedida unidad = new UnidadMedida();
                unidad.setNombre("Unid " + sufijo);
                unidad.setCodigo(sufijo);
                em.persist(unidad);
                producto = new Producto();
                producto.setCategoria(categoria);
                producto.setUnidadMedida(unidad);
                producto.setCodigoProducto("P" + sufijo);
                producto.setNombre("Producto aislamiento");
                producto.setPrecioUnitarioVenta(new BigDecimal("10.00"));
                producto.setTipoAfectacionIgv(TipoAfectacionIgv.GRAVADO);
                em.persist(producto);
                ProductoSucursal pa = new ProductoSucursal();
                pa.setProducto(producto);
                pa.setSucursal(a);
                pa.setStockMinimo(new BigDecimal("5"));
                em.persist(pa);
                ProductoSucursal pb = new ProductoSucursal();
                pb.setProducto(producto);
                pb.setSucursal(b);
                pb.setStockMinimo(BigDecimal.ZERO);
                em.persist(pb);
                cliente = new Cliente();
                cliente.setRuc("20987654321");
                cliente.setRazonSocial("Cliente aislamiento");
                em.persist(cliente);
                ventaA = serieExistente(a, "VENTA");
                facturaA = serieExistente(a, "FACTURA");
                ventaB = serieNueva(b, "VENTA", "V" + sufijo);
                facturaB = serieNueva(b, "FACTURA", "F" + sufijo);
                em.flush();
                tokenA = login(admin.getCorreo(), a.getId());
                tokenB = login(usuarioB.getCorreo(), b.getId());
                ajuste(tokenA, almacenA, "10");
                ajuste(tokenB, almacenB, "100");
        }

        private Almacen almacen(Sucursal sucursal, String codigo) {
                Almacen x = new Almacen();
                x.setSucursal(sucursal);
                x.setCodigo(codigo);
                em.persist(x);
                return x;
        }

        private Serie serieNueva(Sucursal sucursal, String tipo, String codigo) {
                Serie x = new Serie();
                x.setSucursal(sucursal);
                x.setTipoDocumento(tipo);
                x.setSerie(codigo);
                em.persist(x);
                return x;
        }

        private Serie serieExistente(Sucursal sucursal, String tipo) {
                return series.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursal.getId(), tipo).getFirst();
        }

        private String login(String email, UUID sucursalId) throws Exception {
                var res = mvc
                                .perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                                                .content(json.writeValueAsString(
                                                                new InicioSesionRequest(email, password))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.usuario.sucursalId").value(sucursalId.toString()))
                                .andReturn();
                return json.readTree(res.getResponse().getContentAsString()).get("tokenAcceso").asText();
        }

        private void ajuste(String token, Almacen almacen, String cantidad) throws Exception {
                mvc.perform(post("/api/inventario/ajuste").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(new RegistrarAjusteInventarioRequest(almacen.getId(),
                                                producto.getId(),
                                                "EN", new BigDecimal(cantidad), "Carga prueba", "Aislamiento"))))
                                .andExpect(status().isCreated());
        }

        private RegistrarVentaRequest solicitudVenta(Serie venta, Serie factura, String cantidad) {
                return new RegistrarVentaRequest(
                                cliente.getId(),
                                null,
                                Moneda.PEN,
                                FormaPago.CONTADO,
                                List.of(
                                                new ItemVentaRequest(
                                                                producto.getId(),
                                                                new BigDecimal(cantidad),
                                                                new BigDecimal("10"),
                                                                BigDecimal.ZERO)));
        }

        private JsonNode vender(String token, Serie venta, Serie factura, String cantidad) throws Exception {
                return json.readTree(mvc
                                .perform(post("/api/venta/registrar").header("Authorization", "Bearer " + token)
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(json.writeValueAsString(
                                                                solicitudVenta(venta, factura, cantidad))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        }

        private JsonNode getJson(String token, String ruta) throws Exception {
                return json.readTree(mvc.perform(get(ruta).header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        }

        private void stock(String token, String fisico, String reserva, String disponible) throws Exception {
                var p = getJson(token, "/api/producto/buscar/" + producto.getId());
                assertThat(p.get("stockFisico").decimalValue()).isEqualByComparingTo(fisico);
                assertThat(p.get("stockReservado").decimalValue()).isEqualByComparingTo(reserva);
                assertThat(p.get("stockDisponible").decimalValue()).isEqualByComparingTo(disponible);
        }

        @Test
        void pdfProformaExigeVentasYRespetaLaSucursal() throws Exception {
                String proforma = json.readTree(mvc.perform(post("/api/proforma/crear")
                                .header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(new CrearProformaRequest(cliente.getId(), Moneda.USD,
                                                null, null, List.of(new ItemProformaRequest(producto.getId(),
                                                BigDecimal.ONE, new BigDecimal("10.4567"), BigDecimal.ZERO))))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                                .path("id").asText();
                String ruta = "/api/proforma/" + proforma + "/pdf";
                a.getEmpresa().setRazonSocial("Emisor vigente de proforma");
                em.flush();
                byte[] pdf = mvc.perform(get(ruta).header("Authorization", "Bearer " + tokenA))
                                .andExpect(status().isOk())
                                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                                .andExpect(header().string("Content-Disposition", "attachment; filename=proforma-" + proforma + ".pdf"))
                                .andReturn().getResponse().getContentAsByteArray();
                assertThat(textoPdf(pdf)).contains("Emisor vigente de proforma", "10.4567", "US$ 12.34", "Fecha de vencimiento");
                mvc.perform(get(ruta).header("Authorization", "Bearer " + tokenB))
                                .andExpect(status().isNotFound());
                mvc.perform(get("/api/proforma/" + UUID.randomUUID() + "/pdf")
                                .header("Authorization", "Bearer " + tokenA)).andExpect(status().isNotFound());
                mvc.perform(get(ruta).header("Authorization", "Bearer " + tokenConModulos(Set.of())))
                                .andExpect(status().isForbidden());
        }

        @Test
        void pdfGreInternaExigeAlmacenesYUsaElEmisorHistorico() throws Exception {
                Almacen destino = almacen(a, "D" + UUID.randomUUID().toString().substring(0, 6));
                a.getEmpresa().setRazonSocial("Emisor histórico de guía");
                a.getEmpresa().setDireccionFiscal("Dirección fiscal histórica de guía");
                em.flush();
                var solicitud = new RegistrarTrasladoRequest(almacenA.getId(), destino.getId(), "PUBLICO",
                                "20987654321", "Transporte de prueba", null, null, null, null, null,
                                List.of(new RegistrarTrasladoRequest.DetalleTrasladoRequest(producto.getId(), BigDecimal.ONE)));
                var traslado = json.readTree(mvc.perform(post("/api/traslado/registrar")
                                .header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(solicitud)))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
                String ruta = "/api/gre/" + traslado.path("guiaRemision").path("id").asText() + "/pdf";
                a.getEmpresa().setRazonSocial("Emisor actualizado");
                a.getEmpresa().setDireccionFiscal("Dirección fiscal actualizada");
                em.flush();
                byte[] pdf = mvc.perform(get(ruta).header("Authorization", "Bearer " + tokenA))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
                assertThat(textoPdf(pdf)).contains("Emisor histórico de guía", "Dirección fiscal histórica de guía")
                                .doesNotContain("Emisor actualizado", "Dirección fiscal actualizada");
                mvc.perform(get(ruta).header("Authorization", "Bearer " + tokenB)).andExpect(status().isNotFound());
                String tokenVentas = tokenConModulos(Set.of(modulos.findByCodigo("VENTAS").orElseThrow()));
                mvc.perform(get(ruta).header("Authorization", "Bearer " + tokenVentas)).andExpect(status().isForbidden());
        }

        private String tokenConModulos(Set<Modulo> autoridades) throws Exception {
                Rol rol = new Rol();
                rol.setNombre("Consulta " + UUID.randomUUID());
                rol.setModulos(autoridades);
                em.persist(rol);
                Usuario consulta = new Usuario();
                consulta.setSucursal(a);
                consulta.setRol(rol);
                consulta.setNombre("Usuario");
                consulta.setApellido("Consulta");
                consulta.setCorreo("consulta." + UUID.randomUUID() + "@test.com");
                consulta.setPasswordHash(admin.getPasswordHash());
                em.persist(consulta);
                em.flush();
                return login(consulta.getCorreo(), a.getId());
        }

        @Test
        void reservasDisponibilidadYAlertasSonLocales() throws Exception {
                stock(tokenA, "10", "0", "10");
                stock(tokenB, "100", "0", "100");
                JsonNode va = vender(tokenA, ventaA, facturaA, "6");
                JsonNode vb = vender(tokenB, ventaB, facturaB, "20");
                assertThat(va.get("numeroCompleto").asText()).startsWith(ventaA.getSerie() + "-");
                assertThat(vb.get("numeroCompleto").asText()).startsWith(ventaB.getSerie() + "-");
                stock(tokenA, "10", "6", "4");
                stock(tokenB, "100", "20", "80");
                assertThat(productosSucursales.findByProductoIdAndSucursalId(producto.getId(), a.getId()).orElseThrow()
                                .getStockReservado()).isEqualByComparingTo("6");
                assertThat(productosSucursales.findByProductoIdAndSucursalId(producto.getId(), b.getId()).orElseThrow()
                                .getStockReservado()).isEqualByComparingTo("20");
                String ventasA = getJson(tokenA, "/api/venta/listarTodo").toString();
                assertThat(ventasA).contains(va.get("id").asText()).doesNotContain(vb.get("id").asText());
                String titulo = "Alerta de Stock Bajo: " + producto.getCodigoProducto();
                assertThat(getJson(tokenA, "/api/notificaciones/misNotificaciones").toString()).contains(titulo);
                assertThat(getJson(tokenB, "/api/notificaciones/misNotificaciones").toString()).doesNotContain(titulo);
                assertThat(getJson(tokenA, "/api/auditoria/listar?size=100").toString())
                                .contains(usuarioB.getId().toString());
                mvc.perform(get("/api/venta/buscar/" + vb.get("id").asText()).header("Authorization",
                                "Bearer " + tokenA))
                                .andExpect(status().isNotFound());
                mvc.perform(get("/api/comprobante/" + vb.get("factura").get("id").asText() + "/pdf").header(
                                "Authorization",
                                "Bearer " + tokenA)).andExpect(status().isNotFound());
        }

        @Test
        void ventaSinSerieFacturaNoReservaNiConsumeCorrelativo() throws Exception {
                long inicial = ventaA.getUltimoCorrelativo();
                mvc.perform(patch("/api/serie/desactivar/" + facturaA.getId()).header("Authorization",
                                "Bearer " + tokenA))
                                .andExpect(status().isNoContent());
                mvc.perform(post("/api/venta/registrar").header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(solicitudVenta(ventaA, facturaA, "2"))))
                                .andExpect(status().isConflict());
                stock(tokenA, "10", "0", "10");
                assertThat(series.findById(ventaA.getId()).orElseThrow().getUltimoCorrelativo()).isEqualTo(inicial);
        }

        @Test
        void ventaNoPuedeUsarStockDeOtraSucursal() throws Exception {
                mvc.perform(post("/api/venta/registrar").header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(solicitudVenta(ventaA, facturaA, "11"))))
                                .andExpect(status().isBadRequest());
                stock(tokenA, "10", "0", "10");
                stock(tokenB, "100", "0", "100");
        }

        @Test
        void administracionEmpresarialDeAlmacenesMantieneElInventarioLocal() throws Exception {
                assertThat(getJson(tokenA, "/api/almacen/listarTodo").toString()).contains(almacenA.getId().toString())
                                .doesNotContain(almacenB.getId().toString());
                assertThat(getJson(tokenA, "/api/almacen/administracion").toString())
                                .contains(almacenA.getId().toString(), almacenB.getId().toString());
                assertThat(getJson(tokenA, "/api/almacen/administracion/" + almacenB.getId()).get("sucursalId").asText())
                                .isEqualTo(b.getId().toString());
                assertThat(getJson(tokenA, "/api/inventario/stock/producto/" + producto.getId()).toString())
                                .doesNotContain(almacenB.getId().toString());
                mvc.perform(get("/api/inventario/stock/almacen/" + almacenB.getId())
                                .header("Authorization", "Bearer " + tokenA))
                                .andExpect(status().isNotFound());
                mvc.perform(post("/api/inventario/ajuste").header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json.writeValueAsString(new RegistrarAjusteInventarioRequest(almacenB.getId(),
                                                producto.getId(), "EN", BigDecimal.ONE, "Ajuste remoto", "Aislamiento"))))
                                .andExpect(status().isNotFound());
                stock(tokenB, "100", "0", "100");

                Almacen vacio = almacen(b, "VACIO");
                Almacen enRevision = almacen(b, "REVISION");
                ProductoAlmacen stockEnRevision = new ProductoAlmacen();
                stockEnRevision.setAlmacen(enRevision);
                stockEnRevision.setProducto(producto);
                stockEnRevision.setStockFisico(BigDecimal.ONE);
                stockEnRevision.setStockRevision(BigDecimal.ONE);
                em.persist(stockEnRevision);
                mvc.perform(patch("/api/almacen/desactivar/" + vacio.getId()).header("Authorization", "Bearer " + tokenA))
                                .andExpect(status().isNoContent());
                assertThat(getJson(tokenA, "/api/almacen/administracion/" + vacio.getId()).get("estado").asBoolean())
                                .isFalse();
                mvc.perform(patch("/api/almacen/desactivar/" + almacenB.getId())
                                .header("Authorization", "Bearer " + tokenA))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("stock")));
                mvc.perform(patch("/api/almacen/desactivar/" + enRevision.getId())
                                .header("Authorization", "Bearer " + tokenA))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("revisión")));
        }

        @Test
        void usuariosSePuedenCrearConsultarYEditarEnLaEmpresa() throws Exception {
                var local = new CrearUsuarioRequest(null, "Local", "Prueba",
                                "local." + UUID.randomUUID() + "@test.com", password, admin.getRol().getId());
                mvc.perform(post("/api/usuario/registrar").header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(local)))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.sucursalId").value(a.getId().toString()));

                var remoto = new CrearUsuarioRequest(b.getId(), "Remoto", "Prueba",
                                "remoto." + UUID.randomUUID() + "@test.com", password, admin.getRol().getId());
                mvc.perform(post("/api/usuario/registrar").header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(remoto)))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.sucursalId").value(b.getId().toString()));
                login(remoto.correo(), b.getId());
                assertThat(getJson(tokenA, "/api/usuario/listarTodo").toString())
                                .contains(usuarioB.getId().toString());
                assertThat(getJson(tokenA, "/api/usuario/buscar/" + usuarioB.getId()).get("sucursalId").asText())
                                .isEqualTo(b.getId().toString());

                mvc.perform(patch("/api/usuario/actualizar").header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(
                                        new ActualizarUsuarioRequest(usuarioB.getId(), "Editado", null, null, null, null))))
                                .andExpect(status().isNoContent());
                JsonNode actualizado = getJson(tokenA, "/api/usuario/buscar/" + usuarioB.getId());
                assertThat(actualizado.get("nombre").asText()).isEqualTo("Editado");
                assertThat(actualizado.get("sucursalId").asText()).isEqualTo(b.getId().toString());
        }
}
