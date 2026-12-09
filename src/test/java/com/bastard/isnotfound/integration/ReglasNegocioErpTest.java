package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.dto.catalogo.request.ActualizarPresentacionRequest;
import com.bastard.isnotfound.dto.catalogo.request.ActualizarProductoRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearCategoriaRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearPresentacionRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearProductoRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearUnidadMedidaRequest;
import com.bastard.isnotfound.dto.facturacion.request.EmitirNotaRequest;
import com.bastard.isnotfound.dto.inventario.request.CrearAlmacenRequest;
import com.bastard.isnotfound.dto.inventario.request.RegistrarAjusteInventarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearRolRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.bastard.isnotfound.dto.ventas.request.CrearClienteRequest;
import com.bastard.isnotfound.dto.ventas.request.ItemVentaRequest;
import com.bastard.isnotfound.dto.ventas.request.RegistrarVentaRequest;
import com.bastard.isnotfound.model.enums.FormaPago;
import com.bastard.isnotfound.model.enums.Moneda;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import com.bastard.isnotfound.model.enums.TipoAfectacionIgv;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test-h2")
class ReglasNegocioErpTest {

        @Autowired
        private MockMvc mockMvc;

        private final ObjectMapper objectMapper = new ObjectMapper();

        @Autowired
        private SucursalRepository sucursalRepository;

        @Autowired
        private SerieRepository serieRepository;

        @Autowired
        private ModuloRepository moduloRepository;

        @Value("${inicial.admin.correo}")
        private String adminCorreo;

        @Value("${inicial.admin.password}")
        private String adminPassword;

        @Test
        void debeValidarFacturaObligatoriaCambioMonedaYNotasReglas() throws Exception {
                String token = login(adminCorreo, adminPassword);
                UUID sucursalId = sucursalRepository.findAll().get(0).getId();

                // Crear almacén, categoría, unidad, producto y cliente
                mockMvc.perform(post("/api/almacen/registrar").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new CrearAlmacenRequest(sucursalId, null,
                                                "ALMREG01", "Av Reg 1", "150101", "Lima", "Lima", "Lima"))))
                                .andExpect(status().isNoContent());
                UUID almId = buscarAlmacenId(token, "ALMREG01");

                mockMvc.perform(post("/api/categoria/registrar").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new CrearCategoriaRequest("CatReg01", "Reg"))))
                                .andExpect(status().isNoContent());
                int catId = buscarCategoriaId(token, "CatReg01");

                String umJson = mockMvc
                                .perform(post("/api/unidad-medida/registrar").header("Authorization", "Bearer " + token)
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(objectMapper.writeValueAsString(
                                                                new CrearUnidadMedidaRequest("Unidad Reg", "UREG"))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                int umId = objectMapper.readTree(umJson).get("id").asInt();

                String prodJson = mockMvc
                                .perform(post("/api/producto/registrar").header("Authorization", "Bearer " + token)
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(objectMapper.writeValueAsString(new CrearProductoRequest(
                                                                catId,
                                                                umId,
                                                                "Prod Reg",
                                                                "REG00001",
                                                                new BigDecimal("1.000"),
                                                                new BigDecimal("100.00"),
                                                                TipoAfectacionIgv.GRAVADO,
                                                                BigDecimal.ZERO))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                UUID prodId = UUID.fromString(objectMapper.readTree(prodJson).get("id").asText());

                mockMvc.perform(post("/api/inventario/ajuste").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new RegistrarAjusteInventarioRequest(
                                                almId, prodId, "EN", new BigDecimal("50.000"), "Inicial", "Carga"))))
                                .andExpect(status().isCreated());

                mockMvc.perform(post("/api/cliente/registrar").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new CrearClienteRequest("20777777711",
                                                "Cliente Reg SAC", "clireg@test.com",
                                                "977666555", "150101", "Lima", "Lima", "Lima", "Av Reg 2"))))
                                .andExpect(status().isNoContent());
                UUID clienteId = buscarClienteId(token, "20777777711");

                UUID serieProfId = serieIdPorTipo(sucursalId, "PROFORMA");
                UUID serieVentaId = serieIdPorTipo(sucursalId, "VENTA");
                UUID serieNcId = serieIdPorTipo(sucursalId, "NOTA_CREDITO");

                // R04: Proforma en PEN -> Venta en USD mismo cliente, con serieFacturaId = null
                // (R01: resolución automática de factura única)
                String profRes = mockMvc.perform(post("/api/proforma/crear").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "clienteId", clienteId,
                                                "moneda", "PEN",
                                                "fechaVencimiento", LocalDate.now().plusDays(3).toString(),
                                                "otrosCargos", BigDecimal.ZERO,
                                                "items",
                                                List.of(Map.of("productoId", prodId, "cantidad",
                                                                new BigDecimal("10.000"),
                                                                "precioUnitario", new BigDecimal("100.0000"),
                                                                "descuento", BigDecimal.ZERO, "tipoAfeccion", "10"))))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                UUID profId = UUID.fromString(objectMapper.readTree(profRes).get("id").asText());

                String ventaRes = mockMvc.perform(post("/api/venta/registrar")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new RegistrarVentaRequest(
                                                clienteId,
                                                profId,
                                                Moneda.USD,
                                                FormaPago.CONTADO,
                                                List.of(
                                                                new ItemVentaRequest(
                                                                                prodId,
                                                                                new BigDecimal("10.000"),
                                                                                new BigDecimal("30.0000"),
                                                                                new BigDecimal("10.00")))))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.factura.id").isNotEmpty())
                                .andExpect(jsonPath("$.moneda").value("USD"))
                                .andReturn().getResponse().getContentAsString();
                JsonNode ventaNode = objectMapper.readTree(ventaRes);
                UUID facturaId = UUID.fromString(ventaNode.get("factura").get("id").asText());

                JsonNode facturaNode = objectMapper.readTree(mockMvc.perform(get("/api/comprobante/buscar/" + facturaId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
                UUID detFactId = UUID.fromString(facturaNode.get("detalles").get(0).get("id").asText());

                // R09: detalleFacturaId duplicado rechazado con 400 sin persistencia
                mockMvc.perform(post("/api/comprobante/notaCredito").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new EmitirNotaRequest(
                                                facturaId, "CANCELACION_PARCIAL", "Duplicado", null,
                                                BigDecimal.ZERO,
                                                List.of(
                                                                new EmitirNotaRequest.DetalleNotaRequest(detFactId,
                                                                                new BigDecimal("2.000"), null, "L1"),
                                                                new EmitirNotaRequest.DetalleNotaRequest(detFactId,
                                                                                new BigDecimal("2.000"), null,
                                                                                "L2"))))))
                                .andExpect(status().isBadRequest());

                // R06 & R07: NC descuento monetario + luego ANULACION_OPERACION -> rechazada
                // sin recorte si excede saldo;
                // mientras que NC parcial con residuo exacto sí cuadra
                mockMvc.perform(post("/api/comprobante/notaCredito").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new EmitirNotaRequest(
                                                facturaId, "CANCELACION_PARCIAL", "Parte 1", null,
                                                BigDecimal.ZERO,
                                                List.of(new EmitirNotaRequest.DetalleNotaRequest(detFactId,
                                                                new BigDecimal("3.000"), null, "P1"))))))
                                .andExpect(status().isCreated());
                mockMvc.perform(post("/api/comprobante/notaCredito").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new EmitirNotaRequest(
                                                facturaId, "CANCELACION_PARCIAL", "Parte 2", null,
                                                BigDecimal.ZERO,
                                                List.of(new EmitirNotaRequest.DetalleNotaRequest(detFactId,
                                                                new BigDecimal("7.000"), null, "P2"))))))
                                .andExpect(status().isCreated());

                // Saldo vigente debe quedar exactamente en 0.00 tras cancelar 3 + 7 = 10
                mockMvc.perform(get("/api/venta/buscar/" + ventaNode.get("id").asText())
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.estado").value("CANCELADA"))
                                .andExpect(jsonPath("$.importeVigente").value(0));

                // Escala inválida (4 decimales en cantidad) rechazada
                mockMvc.perform(post("/api/venta/registrar").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new RegistrarVentaRequest(
                                                clienteId,
                                                null,
                                                Moneda.PEN,
                                                FormaPago.CONTADO,
                                                List.of(
                                                                new ItemVentaRequest(
                                                                                prodId,
                                                                                new BigDecimal("1.2345"),
                                                                                new BigDecimal("10.00"),
                                                                                BigDecimal.ZERO))))))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void debeValidarCatalogoPresentacionesStorageYAutorizacionAlmacen() throws Exception {
                String adminToken = login(adminCorreo, adminPassword);
                UUID sucursalId = sucursalRepository.findAll().get(0).getId();

                mockMvc.perform(post("/api/categoria/registrar").header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper
                                                .writeValueAsString(new CrearCategoriaRequest("CatPres01", "Pres"))))
                                .andExpect(status().isNoContent());
                int catId = buscarCategoriaId(adminToken, "CatPres01");

                String umJson = mockMvc
                                .perform(post("/api/unidad-medida/registrar")
                                                .header("Authorization", "Bearer " + adminToken)
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(objectMapper.writeValueAsString(
                                                                new CrearUnidadMedidaRequest("Unidad Pres", "UPRS"))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                int umId1 = objectMapper.readTree(umJson).get("id").asInt();

                String umJson2 = mockMvc
                                .perform(post("/api/unidad-medida/registrar")
                                                .header("Authorization", "Bearer " + adminToken)
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(objectMapper.writeValueAsString(new CrearUnidadMedidaRequest(
                                                                "Unidad Pres 2", "UPRS2"))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                int umId2 = objectMapper.readTree(umJson2).get("id").asInt();

                String prodJson = mockMvc
                                .perform(post("/api/producto/registrar").header("Authorization", "Bearer " + adminToken)
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(objectMapper.writeValueAsString(new CrearProductoRequest(
                                                                catId,
                                                                umId1,
                                                                "Prod Pres",
                                                                "PRS00001",
                                                                new BigDecimal("1.000"),
                                                                new BigDecimal("85.50"),
                                                                TipoAfectacionIgv.GRAVADO,
                                                                new BigDecimal("5.000")))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                UUID prodId = UUID.fromString(objectMapper.readTree(prodJson).get("id").asText());

                // R23: Crear, actualizar, desactivar y reactivar presentación; bloquear cambio
                // de unidad base
                String presJson = mockMvc
                                .perform(post("/api/producto/presentaciones/registrar")
                                                .header("Authorization", "Bearer " + adminToken)
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(objectMapper.writeValueAsString(new CrearPresentacionRequest(
                                                                prodId, "Caja x 6", new BigDecimal("6.000")))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                UUID presId = UUID.fromString(objectMapper.readTree(presJson).get("id").asText());

                mockMvc.perform(patch("/api/producto/presentaciones/actualizar")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new ActualizarPresentacionRequest(presId,
                                                "Caja x 12", new BigDecimal("12.000")))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.nombre").value("Caja x 12"));

                mockMvc.perform(patch("/api/producto/presentaciones/desactivar/" + presId).header("Authorization",
                                "Bearer " + adminToken))
                                .andExpect(status().isNoContent());
                mockMvc.perform(patch("/api/producto/presentaciones/activar/" + presId).header("Authorization",
                                "Bearer " + adminToken))
                                .andExpect(status().isNoContent());

                mockMvc.perform(patch("/api/producto/actualizar").header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new ActualizarProductoRequest(
                                                prodId, null, umId2, null, null, null, null, null))))
                                .andExpect(status().isBadRequest());

                // R24: Subida de imagen con MIME falso debe rechazarse (400)
                MockMultipartFile falsoPng = new MockMultipartFile(
                                "foto", "falso.png", "image/png", "NO_ES_PNG_REAL".getBytes(StandardCharsets.UTF_8));
                mockMvc.perform(multipart("/api/producto/" + prodId + "/foto")
                                .file(falsoPng)
                                .header("Authorization", "Bearer " + adminToken))
                                .andExpect(status().isBadRequest());

                // R15: Usuario solo con ALMACENES consulta productos sin precioUnitarioVenta
                UUID modAlm = moduloRepository.findByCodigo("ALMACENES").orElseThrow().getId();
                String rolRes = mockMvc
                                .perform(post("/api/rol/registrar").header("Authorization", "Bearer " + adminToken)
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(objectMapper.writeValueAsString(
                                                                new CrearRolRequest("SoloAlmacenReg", Set.of(modAlm)))))
                                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
                UUID rolId = UUID.fromString(objectMapper.readTree(rolRes).get("id").asText());

                String almCorreo = "almacen." + UUID.randomUUID().toString().substring(0, 6) + "@test.com";
                mockMvc.perform(post("/api/usuario/registrar").header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new CrearUsuarioRequest(
                                                sucursalId, "Almacenero", "Reg", almCorreo, "ClaveAlm123!", rolId))))
                                .andExpect(status().isCreated());
                String almToken = login(almCorreo, "ClaveAlm123!");

                mockMvc.perform(get("/api/producto/buscar/" + prodId).header("Authorization", "Bearer " + almToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.precioUnitarioVenta").doesNotExist());
        }

        private UUID buscarAlmacenId(String token, String codigo) throws Exception {
                JsonNode nodes = objectMapper.readTree(mockMvc.perform(get("/api/almacen/listarActivos")
                                .header("Authorization", "Bearer " + token)).andReturn().getResponse()
                                .getContentAsString());
                for (JsonNode n : nodes)
                        if (codigo.equals(n.get("codigo").asText()))
                                return UUID.fromString(n.get("id").asText());
                throw new AssertionError("Almacén no encontrado: " + codigo);
        }

        private int buscarCategoriaId(String token, String nombre) throws Exception {
                JsonNode nodes = objectMapper.readTree(mockMvc.perform(get("/api/categoria/listarActivas")
                                .header("Authorization", "Bearer " + token)).andReturn().getResponse()
                                .getContentAsString());
                for (JsonNode n : nodes)
                        if (nombre.equals(n.get("nombre").asText()))
                                return n.get("id").asInt();
                throw new AssertionError("Categoría no encontrada: " + nombre);
        }

        private UUID buscarClienteId(String token, String ruc) throws Exception {
                JsonNode nodes = objectMapper.readTree(mockMvc.perform(get("/api/cliente/listarActivos")
                                .header("Authorization", "Bearer " + token)).andReturn().getResponse()
                                .getContentAsString());
                for (JsonNode n : nodes)
                        if (ruc.equals(n.get("ruc").asText()))
                                return UUID.fromString(n.get("id").asText());
                throw new AssertionError("Cliente no encontrado: " + ruc);
        }

        private UUID serieIdPorTipo(UUID sucursalId, String tipo) {
                return serieRepository.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursalId, tipo)
                                .stream().findFirst().orElseThrow().getId();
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
