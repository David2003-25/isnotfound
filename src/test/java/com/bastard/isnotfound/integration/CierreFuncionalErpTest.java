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
import org.springframework.test.util.AopTestUtils;
import com.bastard.isnotfound.model.enums.TipoAfectacionIgv;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import com.bastard.isnotfound.dto.seguridad.request.CrearRolRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.dto.catalogo.request.ActualizarProductoRequest;
import com.bastard.isnotfound.dto.ventas.request.ActualizarClienteRequest;
import com.bastard.isnotfound.repository.ventas.ProformaRepository;
import com.bastard.isnotfound.repository.ventas.VentaRepository;
import com.bastard.isnotfound.repository.facturacion.ComprobanteRepository;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.service.facturacion.ComprobanteService;
import com.bastard.isnotfound.model.enums.EstadoProforma;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.reset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static com.bastard.isnotfound.integration.PdfErpTestSupport.textoPdf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test-h2")
class CierreFuncionalErpTest {

        @Autowired
        private MockMvc mockMvc;

        private final ObjectMapper objectMapper = new ObjectMapper();

        @Autowired
        private SucursalRepository sucursalRepository;

        @Autowired
        private SerieRepository serieRepository;

        @Autowired
        private ProformaRepository proformaRepository;
        @Autowired
        private VentaRepository ventaRepository;
        @Autowired
        private ComprobanteRepository comprobanteRepository;
        @Autowired
        private ModuloRepository moduloRepository;
        @Autowired
        private TransactionTemplate transactionTemplate;
        @MockitoSpyBean
        private ComprobanteService comprobanteService;

        @Value("${inicial.admin.correo}")
        private String adminCorreo;

        @Value("${inicial.admin.password}")
        private String adminPassword;

        @Test
        void debeRechazarOperacionesInvalidasYConservarConsistencia() throws Exception {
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
                                new CrearAlmacenRequest(sucursalId, null, "ALMCIE01", "Av. Uno 100", "150101", "Lima",
                                                "Lima", "Lima"),
                                204);
                postJson("/api/almacen/registrar", token,
                                new CrearAlmacenRequest(sucursalId, null, "ALMCIE02", "Av. Dos 200", "150101", "Lima",
                                                "Lima", "Lima"),
                                204);

                JsonNode almacenesNode = objectMapper.readTree(mockMvc.perform(get("/api/almacen/listarActivos")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString());
                UUID alm1Id = null;
                UUID alm2Id = null;
                for (JsonNode n : almacenesNode) {
                        if ("ALMCIE01".equals(n.get("codigo").asText()))
                                alm1Id = UUID.fromString(n.get("id").asText());
                        if ("ALMCIE02".equals(n.get("codigo").asText()))
                                alm2Id = UUID.fromString(n.get("id").asText());
                }
                assertThat(alm1Id).isNotNull();
                assertThat(alm2Id).isNotNull();

                // 3. Crear categoría, unidad de medida, producto (stockMinimo = 620 para probar
                // alerta en compra/venta), proveedor y asociación
                postJson("/api/categoria/registrar", token,
                                new CrearCategoriaRequest("CatCierre01", "Categoria integral"), 204);
                JsonNode cats = objectMapper.readTree(mockMvc.perform(get("/api/categoria/listarActivas")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
                int catId = -1;
                for (JsonNode n : cats) {
                        if ("CatCierre01".equals(n.get("nombre").asText()))
                                catId = n.get("id").asInt();
                }
                assertThat(catId).isPositive();

                String umJson = postJson("/api/unidad-medida/registrar", token,
                                new CrearUnidadMedidaRequest("Unidad Cierre", "UNI-CIE"), 201);
                int umId = objectMapper.readTree(umJson).get("id").asInt();

                String prodJson = postJson("/api/producto/registrar", token,
                                new CrearProductoRequest(
                                                catId,
                                                umId,
                                                "Producto Integral §11.1",
                                                "CIE00001",
                                                new BigDecimal("1.000"),
                                                new BigDecimal("100.00"),
                                                TipoAfectacionIgv.GRAVADO,
                                                new BigDecimal("620.000")),
                                201);
                UUID prodId = UUID.fromString(objectMapper.readTree(prodJson).get("id").asText());

                postJson("/api/proveedor/registrar", token,
                                new CrearProveedorRequest("RUC", "20999999912", "Proveedor Integral SAC", "ProvInt",
                                                "provcie@test.com", "999888777", "Perú", "Av. Prov 123", "Juan"),
                                204);
                JsonNode provs = objectMapper.readTree(mockMvc.perform(get("/api/proveedor/listarActivos")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
                UUID provId = null;
                for (JsonNode n : provs) {
                        if ("20999999912".equals(n.get("numeroDocumento").asText()))
                                provId = UUID.fromString(n.get("id").asText());
                }
                assertThat(provId).isNotNull();

                String ppJson = postJson("/api/producto-proveedor/asociar", token,
                                new AsociarProductoProveedorRequest(prodId, provId, "PP-CIE-01",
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
                                                "fechaEstimada",
                                                LocalDate.now(ZoneId.of("America/Lima")).plusDays(5).toString(),
                                                "items", List.of(new ItemPedidoRequest(ppId, new BigDecimal("1000.000"),
                                                                new BigDecimal("50.0000"), BigDecimal.ZERO))),
                                201);
                JsonNode pedidoNode = objectMapper.readTree(pedJson);

                assertThat(pedidoNode.get("subtotal").decimalValue())
                                .isEqualByComparingTo("50000.00");

                assertThat(pedidoNode.has("igv")).isFalse();

                assertThat(pedidoNode.has("tasaImpuesto")).isFalse();

                assertThat(pedidoNode.has("otrosCargos")).isFalse();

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

                assertThat(compraNode.has("tasaImpuesto")).isFalse();

                assertThat(compraNode.has("igv")).isFalse();

                assertThat(compraNode.has("otrosCargos")).isFalse();

                assertThat(compraNode.get("importeTotal").decimalValue())
                                .isEqualByComparingTo("50000.00");
                verificarStocks(token, prodId, "1000.000", "0.000", "0.000", "1000.000");

                // Segunda compra del mismo pedido: el pedido ya está ATENDIDO.
                long correlativoCompra = correlativo(serieCompraId);
                postJson("/api/compra/registrar", token,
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
                                400);
                compraNode = objectMapper.readTree(compJson);

                assertThat(compraNode.get("subtotal").decimalValue())
                                .isEqualByComparingTo("50000.00");

                assertThat(compraNode.has("tasaImpuesto")).isFalse();

                assertThat(compraNode.has("igv")).isFalse();

                assertThat(compraNode.has("otrosCargos")).isFalse();

                assertThat(compraNode.get("importeTotal").decimalValue())
                                .isEqualByComparingTo("50000.00");
                verificarStocks(token, prodId, "1000", "0", "0", "1000");

                // 5. Cliente y Proforma 500 unidades -> 1000 / 0 / 0 / 1000 (no reserva)
                postJson("/api/cliente/registrar", token,
                                new CrearClienteRequest("20888888812", "Cliente Integral SAC", "clicie@test.com",
                                                "988777666", "150101", "Lima", "Lima", "Lima", "Av. Cliente 456"),
                                204);
                JsonNode clis = objectMapper.readTree(mockMvc.perform(get("/api/cliente/listarActivos")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
                UUID clienteId = null;
                for (JsonNode n : clis) {
                        if ("20888888812".equals(n.get("ruc").asText()))
                                clienteId = UUID.fromString(n.get("id").asText());
                }
                assertThat(clienteId).isNotNull();

                String profJson = postJson("/api/proforma/crear", token,
                                Map.of(
                                                "clienteId", clienteId,
                                                "moneda", "PEN",
                                                "fechaVencimiento",
                                                LocalDate.now(ZoneId.of("America/Lima")).plusDays(7).toString(),
                                                "observaciones", "Cotización §11.1",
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
                RegistrarVentaRequest solicitudVenta = new RegistrarVentaRequest(
                                clienteId,
                                proformaId,
                                Moneda.PEN,
                                FormaPago.CONTADO,
                                List.of(
                                                new ItemVentaRequest(
                                                                prodId,
                                                                new BigDecimal("500.000"),
                                                                new BigDecimal("100.0000"),
                                                                BigDecimal.ZERO)));
                long correlativoVenta = correlativo(serieVentaId);
                long correlativoFactura = correlativo(serieFacturaId);
                long cantidadVentas = ventaRepository.count();
                long cantidadComprobantes = comprobanteRepository.count();
                long alertasAntes = contarAlertas(token);

                // Vencer la proforma mediante un fixture persistido, sin esperar al reloj real.
                LocalDate vencimientoOriginal = proformaRepository.findById(proformaId).orElseThrow()
                                .getFechaVencimiento();
                cambiarVencimiento(proformaId, LocalDate.now(ZoneId.of("America/Lima")).minusDays(1));
                postJson("/api/venta/registrar", token, solicitudVenta, 400);
                cambiarVencimiento(proformaId, vencimientoOriginal);
                verificarStocks(token, prodId, "1000", "0", "0", "1000");

                // Simular fallo de factura después de reservar stock, consumir serie y guardar
                // venta.
                // null activa la comprobación explícita de factura obligatoria en VentaService.
                ComprobanteService comprobanteSpy = AopTestUtils.getUltimateTargetObject(comprobanteService);

                doReturn(null).when(comprobanteSpy)
                                .emitirFacturaPorVenta(any(), any(), any(), any());

                try {
                        postJson("/api/venta/registrar", token, solicitudVenta, 400);

                        verify(comprobanteSpy, atLeastOnce())
                                        .emitirFacturaPorVenta(any(), any(), any(), any());

                } finally {
                        reset(comprobanteSpy);
                }
                assertThat(ventaRepository.count()).isEqualTo(cantidadVentas);
                assertThat(comprobanteRepository.count()).isEqualTo(cantidadComprobantes);
                assertThat(ventaRepository.existsByProformaId(proformaId)).isFalse();
                assertThat(proformaRepository.findById(proformaId).orElseThrow().getEstado())
                                .isEqualTo(EstadoProforma.VIGENTE);
                assertThat(correlativo(serieVentaId)).isEqualTo(correlativoVenta);
                assertThat(correlativo(serieFacturaId)).isEqualTo(correlativoFactura);
                assertThat(contarAlertas(token)).isEqualTo(alertasAntes);
                verificarStocks(token, prodId, "1000", "0", "0", "1000");

                String ventaJson = postJson("/api/venta/registrar", token, solicitudVenta, 201);
                postJson("/api/venta/registrar", token, solicitudVenta, 400);
                assertThat(ventaRepository.count()).isEqualTo(cantidadVentas + 1);
                assertThat(contarAlertas(token)).isEqualTo(alertasAntes + 1);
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

                // Despacho mayor al pendiente (500) pero menor al físico (1000).
                long correlativoGre = correlativo(serieGreId);
                postJson("/api/gre/registrar", token,
                                new RegistrarGreVentaRequest(ventaId, alm1Id, "PRIVADO",
                                                null, null, "ABC-123", "12345678", "Chofer Uno", "Q12345678",
                                                "150101", "Av. Cliente 456", "Exceso",
                                                List.of(new RegistrarGreVentaRequest.DetalleGreRequest(detalleVentaId,
                                                                new BigDecimal("501.000")))),
                                400);
                assertThat(correlativo(serieGreId)).isEqualTo(correlativoGre);
                verificarStocks(token, prodId, "1000", "500", "0", "500");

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
                assertThat(textoPdf(grePdf)).contains("GUÍA DE REMISIÓN REMITENTE", "[X] Venta", "Privado",
                                "ABC-123", "12345678", "Chofer Uno", "Q12345678", "Av. Cliente 456",
                                "Documento de referencia", "Firma de conformidad", "Uso académico · Emisión no enviada a SUNAT")
                                .doesNotContain("RUC del transportista");

                // 8. NC CANCELACION_PARCIAL 100 -> 700 / 100 / 0 / 600
                JsonNode facturaNode = objectMapper.readTree(mockMvc.perform(get("/api/comprobante/buscar/" + facturaId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andReturn().getResponse().getContentAsString());
                UUID detalleFacturaId = UUID.fromString(facturaNode.get("detalles").get(0).get("id").asText());

                postJson("/api/comprobante/notaCredito", token,
                                new EmitirNotaRequest(facturaId, "CANCELACION_PARCIAL", "Cancelación 100 unidades",
                                                null,
                                                List.of(new EmitirNotaRequest.DetalleNotaRequest(detalleFacturaId,
                                                                new BigDecimal("100.000"),
                                                                null, "Cancelación"))),
                                201);
                verificarStocks(token, prodId, "700.000", "100.000", "0.000", "600.000");

                // Exceso de cancelación y de crédito monetario: no consumen correlativo.
                long correlativoNc = correlativo(serieNcId);
                postJson("/api/comprobante/notaCredito", token,
                                new EmitirNotaRequest(facturaId, "CANCELACION_PARCIAL", "Exceso", null,
                                                List.of(new EmitirNotaRequest.DetalleNotaRequest(detalleFacturaId,
                                                                new BigDecimal("101.000"), null, "Exceso"))),
                                400);
                postJson("/api/comprobante/notaCredito", token,
                                new EmitirNotaRequest(facturaId, "DESCUENTO", "Exceso monetario", null,
                                                List.of(new EmitirNotaRequest.DetalleNotaRequest(detalleFacturaId,
                                                                null, new BigDecimal("100000.00"), "Exceso"))),
                                400);
                assertThat(correlativo(serieNcId)).isEqualTo(correlativoNc);
                verificarStocks(token, prodId, "700", "100", "0", "600");
                assertThat(contarAlertas(token)).isEqualTo(alertasAntes + 1);

                UUID serieNdId = serieIdPorTipo(sucursalId, "NOTA_DEBITO");
                long correlativoNd = correlativo(serieNdId);
                String rutaComprobantes = "/api/comprobante/listarPorVenta/" + ventaId;
                String comprobantesAntes = mockMvc.perform(get(rutaComprobantes)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                postJson("/api/comprobante/notaDebito", token,
                                Map.of("facturaId", facturaId, "motivo", "CARGOS_ADICIONALES",
                                                "otrosCargos", new BigDecimal("10.00")),
                                400);
                String comprobantesDespues = mockMvc.perform(get(rutaComprobantes)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                assertThat(objectMapper.readTree(comprobantesDespues))
                                .isEqualTo(objectMapper.readTree(comprobantesAntes));
                assertThat(correlativo(serieNdId)).isEqualTo(correlativoNd);
                verificarStocks(token, prodId, "700", "100", "0", "600");

                // La corrección de precio incrementa el importe sin afectar el inventario.
                JsonNode nd = objectMapper.readTree(postJson("/api/comprobante/notaDebito", token,
                                new EmitirNotaRequest(facturaId, "CORRECCION_PRECIO", "Ajuste de precio", null,
                                                List.of(new EmitirNotaRequest.DetalleNotaRequest(detalleFacturaId,
                                                                null, new BigDecimal("10.00"), "Ajuste"))),
                                201));
                assertThat(nd.get("subtotal").decimalValue()).isEqualByComparingTo("10.00");
                assertThat(nd.get("igv").decimalValue()).isEqualByComparingTo("1.80");
                assertThat(nd.get("importeTotal").decimalValue()).isEqualByComparingTo("11.80");
                assertThat(nd.has("otrosCargos")).isFalse();
                verificarStocks(token, prodId, "700", "100", "0", "600");

                // Exceso de devolución (se han despachado 300).
                long correlativoDev = correlativo(serieDevId);
                postJson("/api/devolucion/registrar", token,
                                new RegistrarDevolucionRequest(ventaId, alm1Id, "Exceso", "Prueba",
                                                List.of(new RegistrarDevolucionRequest.DetalleDevolucionRequest(
                                                                detalleVentaId,
                                                                new BigDecimal("301.000")))),
                                400);
                assertThat(correlativo(serieDevId)).isEqualTo(correlativoDev);
                verificarStocks(token, prodId, "700", "100", "0", "600");

                // 9. Devolución 50 -> 750 / 100 / 50 / 600
                String devJson = postJson("/api/devolucion/registrar", token,
                                new RegistrarDevolucionRequest(ventaId, alm1Id, "Producto con falla", "Recibido 50",
                                                List.of(new RegistrarDevolucionRequest.DetalleDevolucionRequest(
                                                                detalleVentaId,
                                                                new BigDecimal("50.000")))),
                                201);
                JsonNode devNode = objectMapper.readTree(devJson);
                UUID devId = UUID.fromString(devNode.get("id").asText());
                UUID detDevId = UUID.fromString(devNode.get("detalles").get(0).get("id").asText());
                verificarStocks(token, prodId, "750.000", "100.000", "50.000", "600.000");

                // Acreditar una devolución recibida no altera el inventario y no permite
                // exceder lo recibido.
                postJson("/api/comprobante/notaCredito", token,
                                new EmitirNotaRequest(facturaId, "DEVOLUCION", "Crédito devolución", devId,
                                                List.of(new EmitirNotaRequest.DetalleNotaRequest(detalleFacturaId,
                                                                new BigDecimal("30.000"), null, "Devolución"))),
                                201);
                postJson("/api/comprobante/notaCredito", token,
                                new EmitirNotaRequest(facturaId, "DEVOLUCION", "Exceso acumulado", devId,
                                                List.of(new EmitirNotaRequest.DetalleNotaRequest(detalleFacturaId,
                                                                new BigDecimal("21.000"), null, "Exceso"))),
                                400);
                verificarStocks(token, prodId, "750", "100", "50", "600");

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
                JsonNode traslado = objectMapper.readTree(postJson("/api/traslado/registrar", token,
                                new RegistrarTrasladoRequest(alm1Id, alm2Id, "PUBLICO",
                                                "20987654321", "Transporte Público de Prueba", null, null, null, null,
                                                null,
                                                List.of(new RegistrarTrasladoRequest.DetalleTrasladoRequest(prodId,
                                                                new BigDecimal("20.000")))),
                                201));
                JsonNode guiaTraslado = traslado.path("guiaRemision");
                long correlativoGreEmitida = correlativo(serieGreId);
                byte[] pdfTraslado = mockMvc.perform(get("/api/gre/" + guiaTraslado.path("id").asText() + "/pdf")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                                .andReturn().getResponse().getContentAsByteArray();
                assertThat(textoPdf(pdfTraslado)).contains(guiaTraslado.path("numeroCompleto").asText(),
                                "[X] Traslado entre establecimientos", "Público", "20987654321", "Transporte Público de Prueba",
                                "Uso académico · Emisión no enviada a SUNAT")
                                .doesNotContain("Placa", "DNI conductor", "Observaciones");
                assertThat(correlativo(serieGreId)).isEqualTo(correlativoGreEmitida);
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
                // Nuevo cruce a stock bajo; una venta posterior mientras sigue bajo no duplica
                // alerta.
                assertThat(contarAlertas(token)).isEqualTo(alertasAntes + 1);
                for (String cantidad : List.of("30.000", "1.000")) {
                        postJson("/api/venta/registrar", token,
                                        new RegistrarVentaRequest(
                                                        clienteId,
                                                        null,
                                                        Moneda.PEN,
                                                        FormaPago.CONTADO,
                                                        List.of(
                                                                        new ItemVentaRequest(
                                                                                        prodId,
                                                                                        new BigDecimal(cantidad),
                                                                                        new BigDecimal("100.0000"),
                                                                                        BigDecimal.ZERO))),
                                        201);
                        assertThat(contarAlertas(token)).isEqualTo(alertasAntes + 2);
                }
                verificarStocks(token, prodId, "740", "131", "0", "609");

                // Los datos históricos de factura no cambian al editar maestros.
                String rutaKardex = "/api/inventario/kardex?productoId=" + prodId;
                List<String> movimientosAntes = leer(token, rutaKardex).findValuesAsText("id");
                String rutaPresentaciones = "/api/producto/" + prodId + "/presentaciones";
                postJson("/api/producto/presentaciones/registrar", token,
                                Map.of("productoId", prodId, "nombre", "Caja histórica", "cantidadPresentacion", 6), 201);
                JsonNode presentacionesAntes = leer(token, rutaPresentaciones);
                String rutaAsociaciones = "/api/producto-proveedor/listarPorProducto/" + prodId;
                JsonNode asociacionesAntes = leer(token, rutaAsociaciones);
                patchJson("/api/cliente/actualizar", token, Map.of("id", clienteId, "ruc", "20999999900"), 400);
                patchJson("/api/proveedor/actualizar", token, Map.of("id", provId, "numeroDocumento", "20999999900"), 400);
                mockMvc.perform(patch("/api/cliente/actualizar").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new ActualizarClienteRequest(clienteId,
                                                "Cliente Cierre Actualizado", null, null, null, null, null, null,
                                                "Nueva dirección", null))))
                                .andExpect(status().isNoContent());
                mockMvc.perform(patch("/api/producto/actualizar").header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new ActualizarProductoRequest(prodId,
                                                null, null, "Producto Cierre Actualizado", null, null, null, null, "cie0002"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(prodId.toString()))
                                .andExpect(jsonPath("$.codigoProducto").value("CIE0002"));
                patchJson("/api/almacen/actualizar", token, Map.of("id", alm1Id, "codigo", "almcienv"), 204);
                verificarStocks(token, prodId, "740", "131", "0", "609");
                assertThat(leer(token, rutaKardex).findValuesAsText("id")).containsExactlyInAnyOrderElementsOf(movimientosAntes);
                assertThat(leer(token, rutaPresentaciones)).isEqualTo(presentacionesAntes);
                JsonNode asociacionesDespues = leer(token, rutaAsociaciones);
                assertThat(asociacionesDespues).hasSize(asociacionesAntes.size());
                for (String campo : List.of("id", "productoId", "proveedorId", "precioReferencial", "codigoProveedor")) {
                        assertThat(asociacionesDespues.get(0).path(campo)).isEqualTo(asociacionesAntes.get(0).path(campo));
                }
                assertThat(leer(token, "/api/almacen/buscar/" + alm1Id).path("codigo").asText()).isEqualTo("ALMCIENV");

                String codigoEstablecimiento = sucursalRepository.findById(sucursalId).orElseThrow().getCodigoEstablecimiento();
                patchJson("/api/sucursal/actualizar", token, Map.of("id", sucursalId, "codigoEstablecimiento", "0099"), 204);
                try {
                        JsonNode facturaDespues = leer(token, "/api/comprobante/buscar/" + facturaId);
                        for (String campo : List.of("receptorRuc", "receptorRazonSocial", "receptorDireccion", "importeTotal",
                                        "numeroCompleto", "detalles")) {
                                assertThat(facturaDespues.get(campo)).as("Snapshot factura: " + campo)
                                                .isEqualTo(facturaNode.get(campo));
                        }
                        assertThat(leerPdf(token, "/api/comprobante/" + facturaId + "/pdf")).isEqualTo(textoPdf(facturaPdf));
                        assertThat(leerPdf(token, "/api/gre/" + greId + "/pdf")).isEqualTo(textoPdf(grePdf));
                        assertThat(leerPdf(token, "/api/proforma/" + proformaId + "/pdf"))
                                        .contains("CIE00001").doesNotContain("CIE0002");
                } finally {
                        patchJson("/api/sucursal/actualizar", token,
                                        Map.of("id", sucursalId, "codigoEstablecimiento", codigoEstablecimiento), 204);
                }
        }

        @Test
        void debeRespetarAutoridadesYFiltrosDeAuditoria() throws Exception {
                String admin = iniciarSesion(adminCorreo, adminPassword);
                UUID sucursalId = sucursalRepository.findAll().get(0).getId();
                UUID modulo = moduloRepository.findByCodigo("VENTAS").orElseThrow().getId();
                UUID rol = UUID.fromString(objectMapper.readTree(postJson("/api/rol/registrar", admin,
                                new CrearRolRequest("Cierre Solo Ventas", Set.of(modulo)), 201)).get("id").asText());
                String correo = "cierre." + UUID.randomUUID() + "@test.com";
                String clave = "ClaveCierre123!";
                postJson("/api/usuario/registrar", admin,
                                new CrearUsuarioRequest(sucursalId, "Prueba", "Cierre", correo, clave, rol), 201);
                String ventas = iniciarSesion(correo, clave);
                for (String ruta : List.of("/api/sucursal/listarActivas", "/api/cliente/listarActivos")) {
                        mockMvc.perform(get(ruta).header("Authorization", "Bearer " + ventas))
                                        .andExpect(status().isOk());
                }
                for (String ruta : List.of("/api/sucursal/listarTodo", "/api/auditoria/listar",
                                "/api/proveedor/listarActivos",
                                "/api/notificaciones/misNotificaciones")) {
                        mockMvc.perform(get(ruta).header("Authorization", "Bearer " + ventas))
                                        .andExpect(status().isForbidden());
                }
                String series = "/api/serie/listarActivasPorTipo/" + sucursalId;
                mockMvc.perform(get(series).param("tipoDocumento", "VENTA").header("Authorization", "Bearer " + ventas))
                                .andExpect(status().isOk());
                mockMvc.perform(get(series).param("tipoDocumento", "COMPRA").header("Authorization",
                                "Bearer " + ventas))
                                .andExpect(status().isForbidden());
                mockMvc.perform(get(series).param("tipoDocumento", "NOTA_CREDITO").header("Authorization",
                                "Bearer " + ventas))
                                .andExpect(status().isBadRequest());
                mockMvc.perform(get(series).param("tipoDocumento", "GRE").header("Authorization", "Bearer " + ventas))
                                .andExpect(status().isBadRequest());
                JsonNode eventos = leer(admin, "/api/auditoria/listar?modulo=usuarios&accion=login&size=100");
                assertThat(eventos.get("content").size()).isPositive();
                for (JsonNode evento : eventos.get("content")) {
                        assertThat(evento.get("modulo").asText()).isEqualTo("USUARIOS");
                        assertThat(evento.get("accion").asText()).isEqualTo("LOGIN");
                }
                assertThat(leer(admin, "/api/auditoria/listar?modulo=INEXISTENTE").get("content").size()).isZero();
        }

        @Test
        void debeConservarEstado500EnDespachoDeError() throws Exception {

                mockMvc.perform(get("/error")
                                .with(request -> {
                                        request.setDispatcherType(DispatcherType.ERROR);
                                        return request;
                                })
                                .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 500)
                                .requestAttr(
                                                RequestDispatcher.ERROR_REQUEST_URI,
                                                "/api/sucursal/listarTodo")
                                .accept(MediaType.APPLICATION_JSON))
                                .andExpect(status().isInternalServerError());
        }

        private String iniciarSesion(String correo, String clave) throws Exception {
                String respuesta = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(new InicioSesionRequest(correo, clave))))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                return objectMapper.readTree(respuesta).get("tokenAcceso").asText();
        }

        private JsonNode leer(String token, String ruta) throws Exception {
                return objectMapper.readTree(mockMvc.perform(get(ruta).header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        }

        private String leerPdf(String token, String ruta) throws Exception {
                return textoPdf(mockMvc.perform(get(ruta).header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        }

        private void patchJson(String ruta, String token, Object cuerpo, int esperado) throws Exception {
                mockMvc.perform(patch(ruta).header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(cuerpo)))
                                .andExpect(status().is(esperado));
        }

        private long correlativo(UUID serieId) {
                return serieRepository.findById(serieId).orElseThrow().getUltimoCorrelativo();
        }

        private void cambiarVencimiento(UUID id, LocalDate fecha) {
                transactionTemplate.executeWithoutResult(status -> {
                        var proforma = proformaRepository.findById(id).orElseThrow();
                        proforma.setFechaVencimiento(fecha);
                });
        }

        private long contarAlertas(String token) throws Exception {
                long cantidad = 0;
                for (JsonNode n : leer(token, "/api/notificaciones/misNotificaciones")) {
                        if ("Alerta de Stock Bajo: CIE00001".equals(n.path("titulo").asText()))
                                cantidad++;
                }
                return cantidad;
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
