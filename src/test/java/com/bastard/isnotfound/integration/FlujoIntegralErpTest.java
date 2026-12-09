package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.dto.catalogo.request.AsociarProductoProveedorRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearCategoriaRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearProductoRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearUnidadMedidaRequest;
import com.bastard.isnotfound.dto.compras.request.DistribucionAlmacenRequest;
import com.bastard.isnotfound.dto.compras.request.ItemCompraRequest;
import com.bastard.isnotfound.dto.compras.request.ItemPedidoRequest;
import com.bastard.isnotfound.dto.compras.request.RegistrarCompraRequest;
import com.bastard.isnotfound.dto.facturacion.request.EmitirNotaRequest;
import com.bastard.isnotfound.dto.inventario.request.CrearAlmacenRequest;
import com.bastard.isnotfound.dto.logistica.request.EvaluarDevolucionRequest;
import com.bastard.isnotfound.dto.logistica.request.RegistrarDevolucionRequest;
import com.bastard.isnotfound.dto.logistica.request.RegistrarGreVentaRequest;
import com.bastard.isnotfound.dto.logistica.request.RegistrarTrasladoRequest;
import com.bastard.isnotfound.dto.proveedor.request.CrearProveedorRequest;
import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.bastard.isnotfound.dto.ventas.request.CrearClienteRequest;
import com.bastard.isnotfound.dto.ventas.request.ItemProformaRequest;
import com.bastard.isnotfound.dto.ventas.request.ItemVentaRequest;
import com.bastard.isnotfound.dto.ventas.request.RegistrarVentaRequest;
import com.bastard.isnotfound.model.enums.FormaPago;
import com.bastard.isnotfound.model.enums.Moneda;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.bastard.isnotfound.model.enums.TipoAfectacionIgv;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test-h2")
class FlujoIntegralErpTest {

        @Autowired
        private MockMvc mockMvc;

        private final ObjectMapper objectMapper = new ObjectMapper();

        @Autowired
        private SucursalRepository sucursalRepository;

        @Autowired
        private SerieRepository serieRepository;

        @Value("${inicial.admin.correo}")
        private String adminCorreo;

        @Value("${inicial.admin.password}")
        private String adminPassword;

        @Test
        void debeEjecutarCicloIntegralErpCompleto() throws Exception {
                // 1. Login administrador
                String loginBody = objectMapper.writeValueAsString(new InicioSesionRequest(adminCorreo, adminPassword));
                MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(loginBody))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.tokenAcceso").isNotEmpty())
                                .andReturn();
                String token = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("tokenAcceso")
                                .asText();

                UUID sucursalId = sucursalRepository.findAll().get(0).getId();

                // 2. Crear dos almacenes en la sucursal principal
                postJson("/api/almacen/registrar", token,
                                new CrearAlmacenRequest(sucursalId, null, "ALMINT01", "Av. Uno 100", "150101", "Lima",
                                                "Lima", "Lima"),
                                204);
                postJson("/api/almacen/registrar", token,
                                new CrearAlmacenRequest(sucursalId, null, "ALMINT02", "Av. Dos 200", "150101", "Lima",
                                                "Lima", "Lima"),
                                204);

                JsonNode almacenesNode = objectMapper.readTree(mockMvc.perform(get("/api/almacen/listarActivos")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString());
                UUID alm1Id = null;
                UUID alm2Id = null;
                for (JsonNode n : almacenesNode) {
                        if ("ALMINT01".equals(n.get("codigo").asText()))
                                alm1Id = UUID.fromString(n.get("id").asText());
                        if ("ALMINT02".equals(n.get("codigo").asText()))
                                alm2Id = UUID.fromString(n.get("id").asText());
                }
                assertThat(alm1Id).isNotNull();
                assertThat(alm2Id).isNotNull();

                // 3. Crear categoría, unidad de medida, producto (stockMinimo = 620 para probar
                // alerta en compra/venta), proveedor y asociación
                postJson("/api/categoria/registrar", token,
                                new CrearCategoriaRequest("CatInt01", "Categoria integral"), 204);
                JsonNode cats = objectMapper.readTree(mockMvc.perform(get("/api/categoria/listarActivas")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
                int catId = -1;
                for (JsonNode n : cats) {
                        if ("CatInt01".equals(n.get("nombre").asText()))
                                catId = n.get("id").asInt();
                }
                assertThat(catId).isPositive();

                String umJson = postJson("/api/unidad-medida/registrar", token,
                                new CrearUnidadMedidaRequest("Unidad Integral", "UNI-INT"), 201);
                int umId = objectMapper.readTree(umJson).get("id").asInt();

                String prodJson = postJson("/api/producto/registrar", token,
                                new CrearProductoRequest(
                                                catId,
                                                umId,
                                                "Producto Integral §11.1",
                                                "INT00001",
                                                new BigDecimal("1.000"),
                                                new BigDecimal("100.00"),
                                                TipoAfectacionIgv.GRAVADO,
                                                new BigDecimal("620.000")),
                                201);
                UUID prodId = UUID.fromString(objectMapper.readTree(prodJson).get("id").asText());

                postJson("/api/proveedor/registrar", token,
                                new CrearProveedorRequest("RUC", "20999999911", "Proveedor Integral SAC", "ProvInt",
                                                "provint@test.com", "999888777", "Perú", "Av. Prov 123", "Juan"),
                                204);
                JsonNode provs = objectMapper.readTree(mockMvc.perform(get("/api/proveedor/listarActivos")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
                UUID provId = null;
                for (JsonNode n : provs) {
                        if ("20999999911".equals(n.get("numeroDocumento").asText()))
                                provId = UUID.fromString(n.get("id").asText());
                }
                assertThat(provId).isNotNull();

                String ppJson = postJson("/api/producto-proveedor/asociar", token,
                                new AsociarProductoProveedorRequest(prodId, provId, "PP-INT-01",
                                                new BigDecimal("50.00"), "PEN"),
                                201);
                UUID ppId = UUID.fromString(objectMapper.readTree(ppJson).get("id").asText());

                UUID seriePedidoId = serieIdPorTipo(sucursalId, "PEDIDO");
                UUID serieCompraId = serieIdPorTipo(sucursalId, "COMPRA");
                UUID serieProformaId = serieIdPorTipo(sucursalId, "PROFORMA");
                UUID serieVentaId = serieIdPorTipo(sucursalId, "VENTA");
                UUID serieFacturaId = serieIdPorTipo(sucursalId, "FACTURA");
                UUID serieGreId = serieIdPorTipo(sucursalId, "GRE");
                UUID serieTrasladoId = serieIdPorTipo(sucursalId, "TRASLADO");
                UUID serieDevId = serieIdPorTipo(sucursalId, "DEVOLUCION");
                UUID serieNcId = serieIdPorTipo(sucursalId, "NOTA_CREDITO");

                // 4. Pedido + Compra 1000 unidades -> 1000 / 0 / 0 / 1000
                String pedJson = postJson("/api/pedido/registrar", token,
                                Map.of(
                                                "proveedorId", provId,
                                                "moneda", "PEN",
                                                "fechaEstimada", LocalDate.now().plusDays(5).toString(),
                                                "items", List.of(new ItemPedidoRequest(ppId, new BigDecimal("1000.000"),
                                                                new BigDecimal("50.0000"), BigDecimal.ZERO))),
                                201);
                JsonNode pedidoNode = objectMapper.readTree(pedJson);

                assertThat(pedidoNode.get("subtotal").decimalValue())
                                .isEqualByComparingTo("50000.00");

                assertThat(pedidoNode.get("igv").decimalValue())
                                .isEqualByComparingTo("0.00");

                assertThat(pedidoNode.get("tasaImpuesto").decimalValue())
                                .isEqualByComparingTo("0.00");

                assertThat(pedidoNode.get("otrosCargos").decimalValue())
                                .isEqualByComparingTo("0.00");

                assertThat(pedidoNode.get("importeTotal").decimalValue())
                                .isEqualByComparingTo("50000.00");
                UUID pedidoId = UUID.fromString(objectMapper.readTree(pedJson).get("id").asText());

                String compJson = postJson("/api/compra/registrar", token,
                                new RegistrarCompraRequest(
                                                pedidoId,
                                                provId,
                                                Moneda.PEN,
                                                List.of(
                                                                new ItemCompraRequest(
                                                                                ppId,
                                                                                new BigDecimal("1000.000"),
                                                                                new BigDecimal("50.0000"),
                                                                                BigDecimal.ZERO,
                                                                                List.of(
                                                                                                new DistribucionAlmacenRequest(
                                                                                                                alm1Id,
                                                                                                                new BigDecimal("1000.000")))))),
                                201);
                JsonNode compraNode = objectMapper.readTree(compJson);

                assertThat(compraNode.get("subtotal").decimalValue())
                                .isEqualByComparingTo("50000.00");

                assertThat(compraNode.get("tasaImpuesto").decimalValue())
                                .isEqualByComparingTo("0.00");

                assertThat(compraNode.get("igv").decimalValue())
                                .isEqualByComparingTo("0.00");

                assertThat(compraNode.get("otrosCargos").decimalValue())
                                .isEqualByComparingTo("0.00");

                assertThat(compraNode.get("importeTotal").decimalValue())
                                .isEqualByComparingTo("50000.00");
                verificarStocks(token, prodId, "1000.000", "0.000", "0.000", "1000.000");

                // 5. Cliente y Proforma 500 unidades -> 1000 / 0 / 0 / 1000 (no reserva)
                postJson("/api/cliente/registrar", token,
                                new CrearClienteRequest("20888888811", "Cliente Integral SAC", "cliint@test.com",
                                                "988777666", "150101", "Lima", "Lima", "Lima", "Av. Cliente 456"),
                                204);
                JsonNode clis = objectMapper.readTree(mockMvc.perform(get("/api/cliente/listarActivos")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
                UUID clienteId = null;
                for (JsonNode n : clis) {
                        if ("20888888811".equals(n.get("ruc").asText()))
                                clienteId = UUID.fromString(n.get("id").asText());
                }
                assertThat(clienteId).isNotNull();

                String profJson = postJson("/api/proforma/crear", token,
                                Map.of(
                                                "clienteId", clienteId,
                                                "moneda", "PEN",
                                                "fechaVencimiento", LocalDate.now().plusDays(7).toString(),
                                                "observaciones", "Cotización §11.1",
                                                "otrosCargos", BigDecimal.ZERO,
                                                "items",
                                                List.of(new ItemProformaRequest(prodId, new BigDecimal("500.000"),
                                                                new BigDecimal("100.0000"), BigDecimal.ZERO))),
                                201);
                JsonNode proformaNode = objectMapper.readTree(profJson);

                assertThat(proformaNode.get("subtotal").decimalValue())
                                .isEqualByComparingTo("50000.00");

                assertThat(proformaNode.get("igv").decimalValue())
                                .isEqualByComparingTo("9000.00");

                assertThat(proformaNode.get("importeTotal").decimalValue())
                                .isEqualByComparingTo("59000.00");

                assertThat(proformaNode.get("detalles")
                                .get(0).get("tipoAfeccion").asText())
                                .isEqualTo("10");
                UUID proformaId = UUID.fromString(objectMapper.readTree(profJson).get("id").asText());
                verificarStocks(token, prodId, "1000.000", "0.000", "0.000", "1000.000");

                // 6. Venta 500 + Factura -> 1000 / 500 / 0 / 500 (dispara alerta porque 500 <=
                // 620)
                String ventaJson = postJson("/api/venta/registrar", token,
                                new RegistrarVentaRequest(
                                                clienteId,
                                                proformaId,
                                                Moneda.PEN,
                                                FormaPago.CONTADO,
                                                List.of(
                                                                new ItemVentaRequest(
                                                                                prodId,
                                                                                new BigDecimal("500.000"),
                                                                                new BigDecimal("100.0000"),
                                                                                BigDecimal.ZERO))),
                                201);
                JsonNode ventaNode = objectMapper.readTree(ventaJson);
                UUID ventaId = UUID.fromString(ventaNode.get("id").asText());
                UUID detalleVentaId = UUID.fromString(ventaNode.get("detalles").get(0).get("id").asText());
                UUID facturaId = UUID.fromString(ventaNode.get("factura").get("id").asText());
                assertThat(ventaNode.get("estado").asText()).isEqualTo("PENDIENTE_DESPACHO");
                verificarStocks(token, prodId, "1000.000", "500.000", "0.000", "500.000");

                byte[] facturaPdf = mockMvc.perform(get("/api/comprobante/" + facturaId + "/pdf")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                                .andReturn().getResponse().getContentAsByteArray();
                assertThat(new String(facturaPdf, 0, 4)).isEqualTo("%PDF");

                // 7. GRE 300 -> 700 / 200 / 0 / 500
                String greJson = postJson("/api/gre/registrar", token,
                                new RegistrarGreVentaRequest(ventaId, alm1Id, "PRIVADO",
                                                null, null, "ABC-123", "12345678", "Chofer Uno", "Q12345678",
                                                "150101", "Av. Cliente 456", "Despacho 300",
                                                List.of(new RegistrarGreVentaRequest.DetalleGreRequest(detalleVentaId,
                                                                new BigDecimal("300.000")))),
                                201);
                UUID greId = UUID.fromString(objectMapper.readTree(greJson).get("id").asText());
                verificarStocks(token, prodId, "700.000", "200.000", "0.000", "500.000");

                byte[] grePdf = mockMvc.perform(get("/api/gre/" + greId + "/pdf")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                                .andReturn().getResponse().getContentAsByteArray();
                assertThat(new String(grePdf, 0, 4)).isEqualTo("%PDF");

                // 8. NC CANCELACION_PARCIAL 100 -> 700 / 100 / 0 / 600
                JsonNode facturaNode = objectMapper.readTree(mockMvc.perform(get("/api/comprobante/buscar/" + facturaId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString());
                UUID detalleFacturaId = UUID.fromString(facturaNode.get("detalles").get(0).get("id").asText());

                postJson("/api/comprobante/notaCredito", token,
                                new EmitirNotaRequest(facturaId, "CANCELACION_PARCIAL", "Cancelación 100 unidades",
                                                null,
                                                BigDecimal.ZERO,
                                                List.of(new EmitirNotaRequest.DetalleNotaRequest(detalleFacturaId,
                                                                new BigDecimal("100.000"), null, "Cancelación"))),
                                201);
                verificarStocks(token, prodId, "700.000", "100.000", "0.000", "600.000");

                // 9. Devolución 50 -> 750 / 100 / 50 / 600
                String devJson = postJson("/api/devolucion/registrar", token,
                                new RegistrarDevolucionRequest(ventaId, alm1Id, "Producto con falla", "Recibido 50",
                                                List.of(new RegistrarDevolucionRequest.DetalleDevolucionRequest(
                                                                detalleVentaId, new BigDecimal("50.000")))),
                                201);
                JsonNode devNode = objectMapper.readTree(devJson);
                UUID devId = UUID.fromString(devNode.get("id").asText());
                UUID detDevId = UUID.fromString(devNode.get("detalles").get(0).get("id").asText());
                verificarStocks(token, prodId, "750.000", "100.000", "50.000", "600.000");

                // 10. Evaluación 40 aptas / 10 baja -> 740 / 100 / 0 / 640
                mockMvc.perform(patch("/api/devolucion/evaluar/" + devId)
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new EvaluarDevolucionRequest(
                                                List.of(new EvaluarDevolucionRequest.DetalleEvaluacionRequest(
                                                                detDevId, new BigDecimal("40.000"),
                                                                new BigDecimal("10.000"), "10 dañadas"))))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.estadoEvaluacion").value("EVALUADA"));
                verificarStocks(token, prodId, "740.000", "100.000", "0.000", "640.000");

                // Verificar saldos operativos de la venta: vendido=500, despachado=300,
                // cancelado=100, pendiente=100, devuelto=50, devolvible=250, entregaNeta=250
                JsonNode ventaFinal = objectMapper.readTree(mockMvc.perform(get("/api/venta/buscar/" + ventaId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString());
                JsonNode det = ventaFinal.get("detalles").get(0);
                assertThat(det.get("cantidad").decimalValue()).isEqualByComparingTo("500.000");
                assertThat(det.get("cantidadDespachada").decimalValue()).isEqualByComparingTo("300.000");
                assertThat(det.get("cantidadCancelada").decimalValue()).isEqualByComparingTo("100.000");
                assertThat(det.get("cantidadPendiente").decimalValue()).isEqualByComparingTo("100.000");
                assertThat(det.get("cantidadDevuelta").decimalValue()).isEqualByComparingTo("50.000");
                assertThat(det.get("cantidadDevolvible").decimalValue()).isEqualByComparingTo("250.000");
                assertThat(det.get("entregaNeta").decimalValue()).isEqualByComparingTo("250.000");

                // 11. Traslado de 20 unidades aptas (stock global sin cambios)
                postJson("/api/traslado/registrar", token,
                                new RegistrarTrasladoRequest(alm1Id, alm2Id, "PRIVADO",
                                                null, null, "XYZ-999", "87654321", "Chofer Dos", "Q87654321",
                                                "Traslado aptas",
                                                List.of(new RegistrarTrasladoRequest.DetalleTrasladoRequest(prodId,
                                                                new BigDecimal("20.000")))),
                                201);
                verificarStocks(token, prodId, "740.000", "100.000", "0.000", "640.000");

                // 12. Verificar Kardex (compra +1000, GRE -300, devolución +50, baja -10,
                // traslado -20/+20 = 6 movimientos)
                JsonNode kardex = objectMapper.readTree(mockMvc
                                .perform(get("/api/inventario/kardex?productoId=" + prodId)
                                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString());
                assertThat(kardex).hasSize(6);

                // 13. Notificaciones y auditoría
                JsonNode notifs = objectMapper.readTree(mockMvc.perform(get("/api/notificaciones/misNotificaciones")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString());
                assertThat(notifs.size()).isGreaterThan(0);

                mockMvc.perform(get("/api/auditoria/listar")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.content").isArray());
        }

        private void verificarStocks(String token, UUID prodId, String fisico, String reservado, String revision,
                        String disponible) throws Exception {
                JsonNode prod = objectMapper.readTree(mockMvc.perform(get("/api/producto/buscar/" + prodId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString());
                assertThat(prod.get("stockFisico").decimalValue()).isEqualByComparingTo(fisico);
                assertThat(prod.get("stockReservado").decimalValue()).isEqualByComparingTo(reservado);
                assertThat(prod.get("stockRevision").decimalValue()).isEqualByComparingTo(revision);
                assertThat(prod.get("stockDisponible").decimalValue()).isEqualByComparingTo(disponible);
        }

        private UUID serieIdPorTipo(UUID sucursalId, String tipo) {
                return serieRepository.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursalId, tipo)
                                .stream().findFirst().orElseThrow().getId();
        }

        private String postJson(String url, String token, Object body, int expectedStatus) throws Exception {
                return mockMvc.perform(post(url)
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(body)))
                                .andExpect(status().is(expectedStatus))
                                .andReturn().getResponse().getContentAsString();
        }
}
