package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.facturacion.ComprobanteRepository;
import com.bastard.isnotfound.repository.ventas.VentaRepository;
import com.bastard.isnotfound.repository.ventas.ProformaRepository;
import com.bastard.isnotfound.model.enums.EstadoProforma;
import com.fasterxml.jackson.databind.JsonNode;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test-h2")
class AfectacionTributariaErpTest {
    @Autowired private MockMvc mvc;
    @Autowired private SucursalRepository sucursales;
    @Autowired private VentaRepository ventas;
    @Autowired private ProformaRepository proformas;
    @Autowired private SerieRepository series;
    @Autowired private ComprobanteRepository comprobantes;
    @Value("${inicial.admin.correo}") private String correo;
    @Value("${inicial.admin.password}") private String password;
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void debeCalcularAfectacionesMixtasYRechazarCambiosTributarios() throws Exception {
        String token = mapper.readTree(mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("correo", correo, "passwordPlano", password))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("tokenAcceso").asText();
        String sufijo = UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
        String codigoAlmacen = "AT" + sufijo;
        UUID sucursal = sucursales.findAll().get(0).getId();
        enviar(token, "/api/almacen/registrar", Map.of("sucursalId", sucursal, "codigo", codigoAlmacen,
                "ubicacion", "Av. Prueba", "ubigeo", "150101", "departamento", "Lima", "provincia", "Lima", "distrito", "Lima"), 204);
        String almacen = buscar(token, "/api/almacen/listarActivos", "codigo", codigoAlmacen).get("id").asText();
        String categoria = "Tributaria " + sufijo;
        enviar(token, "/api/categoria/registrar", Map.of("nombre", categoria, "descripcion", "Prueba"), 204);
        int cat = buscar(token, "/api/categoria/listarActivas", "nombre", categoria).get("id").asInt();
        int unidad = enviar(token, "/api/unidad-medida/registrar", Map.of("nombre", "Unidad " + sufijo, "codigo", sufijo), 201).get("id").asInt();
        List<Map<String,Object>> items = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        String[] afectaciones = {"GRAVADO", "EXONERADO", "INAFECTO"};
        for (int i = 0; i < afectaciones.length; i++) {
            String id = enviar(token, "/api/producto/registrar", Map.of("categoriaId", cat, "unidadMedidaId", unidad,
                    "nombre", "Producto tributario " + sufijo + i, "codigoProducto", "T" + sufijo + i,
                    "pesoUnitario", 1, "precioUnitarioVenta", 100, "stockMinimo", 0,
                    "tipoAfectacionIgv", afectaciones[i]), 201).get("id").asText();
            ids.add(id);
            enviar(token, "/api/inventario/ajuste", Map.of("almacenId", almacen, "productoId", id,
                    "tipo", "EN", "cantidad", 50, "motivo", "Inicial", "descripcion", "Prueba tributaria"), 201);
            items.add(Map.of("productoId", id, "cantidad", 1, "precioUnitario", 100, "descuento", 0));
        }
        String ruc = "20" + String.format("%09d", Math.floorMod(UUID.randomUUID().hashCode(), 1000000000));
        enviar(token, "/api/cliente/registrar", Map.of("ruc", ruc, "razonSocial", "Cliente " + sufijo,
                "correoElectronico", sufijo + "@test.com", "telefono", "977666555", "ubigeo", "150101",
                "departamento", "Lima", "provincia", "Lima", "distrito", "Lima", "direccion", "Av. Prueba"), 204);
        String cliente = buscar(token, "/api/cliente/listarActivos", "ruc", ruc).get("id").asText();
        Map<String,Object> solicitudProforma = Map.of("clienteId", cliente, "moneda", "PEN", "fechaVencimiento",
                LocalDate.now(ZoneId.of("America/Lima")).plusDays(3).toString(), "items", items);
        JsonNode proforma = enviar(token, "/api/proforma/crear", solicitudProforma, 201);
        verificarImportes(proforma, "importeTotal");
        String proformaId = proforma.get("id").asText();
        Map<String,Object> solicitudVenta = Map.of("clienteId", cliente, "proformaId", proformaId,
                "moneda", "PEN", "formaPago", "CONTADO", "items", items);
        cambiarAfectacion(token, ids.get(0), "EXONERADO");
        long facturasAntes = comprobantes.count();
        long correlativoVenta = correlativo(sucursal, "VENTA");
        long correlativoFactura = correlativo(sucursal, "FACTURA");
        enviar(token, "/api/venta/registrar", solicitudVenta, 400);
        assertThat(ventas.existsByProformaId(UUID.fromString(proformaId))).isFalse();
        assertThat(comprobantes.count()).isEqualTo(facturasAntes);
        assertThat(correlativo(sucursal, "VENTA")).isEqualTo(correlativoVenta);
        assertThat(correlativo(sucursal, "FACTURA")).isEqualTo(correlativoFactura);
        for (String id : ids) {
            JsonNode producto = consultar(token, "/api/producto/buscar/" + id);
            assertThat(producto.path("stockReservado").isNumber()).isTrue();
            assertThat(producto.path("stockReservado").decimalValue()).isEqualByComparingTo("0");
        }
        assertThat(proformas.findById(UUID.fromString(proformaId)).orElseThrow().getEstado()).isEqualTo(EstadoProforma.VIGENTE);
        cambiarAfectacion(token, ids.get(0), "GRAVADO");
        JsonNode venta = enviar(token, "/api/venta/registrar", solicitudVenta, 201);
        verificarImportes(venta, "importeTotalOriginal");
        String facturaId = venta.get("factura").get("id").asText();
        JsonNode factura = consultar(token, "/api/comprobante/buscar/" + facturaId);
        verificarImportes(factura, "importeTotal");
        cambiarAfectacion(token, ids.get(0), "EXONERADO");
        JsonNode historica = consultar(token, "/api/comprobante/buscar/" + facturaId);
        verificarImportes(historica, "importeTotal");
        assertThat(historica.get("detalles")).isEqualTo(factura.get("detalles"));

        // Las notas deben utilizar la afectación histórica, no la del catálogo.
        List<Map<String, Object>> ajustesCredito = new ArrayList<>();
        List<Map<String, Object>> ajustesDebito = new ArrayList<>();
        for (JsonNode detalle : factura.path("detalles")) {
            String detalleId = detalle.path("id").asText();
            ajustesCredito.add(Map.of("detalleFacturaId", detalleId, "montoAjuste", 10));
            ajustesDebito.add(Map.of("detalleFacturaId", detalleId, "montoAjuste", 20));
        }
        JsonNode nc = enviar(token, "/api/comprobante/notaCredito", Map.of(
                "facturaId", facturaId, "motivo", "DESCUENTO", "detalles", ajustesCredito), 201);
        verificarNota(nc, "10", "1.80", "31.80");

        JsonNode nd = enviar(token, "/api/comprobante/notaDebito", Map.of(
                "facturaId", facturaId, "motivo", "CORRECCION_PRECIO", "detalles", ajustesDebito), 201);
        verificarNota(nd, "20", "3.60", "63.60");

        // La factura original no se modifica por la emisión de notas.
        JsonNode facturaFinal = consultar(token, "/api/comprobante/buscar/" + facturaId);
        verificarImportes(facturaFinal, "importeTotal");
        assertThat(facturaFinal.get("detalles")).isEqualTo(factura.get("detalles"));

        verificarPdfFactura(token, facturaId);
        verificarDevolucionConRedondeo(token, cliente, almacen, ids, items);

    }

    private void verificarPdfFactura(String token, String facturaId) throws Exception {
        byte[] pdf = mvc.perform(get("/api/comprobante/" + facturaId + "/pdf")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();

        PdfReader reader = new PdfReader(pdf);
        try {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder texto = new StringBuilder();
            for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
                texto.append(extractor.getTextFromPage(pagina)).append(' ');
            }
            String contenido = texto.toString().replaceAll("\\s+", " ");
            assertThat(contenido).contains("DOCUMENTO SIMULADO - SIN VALIDEZ TRIBUTARIA");
            assertThat(contenido).containsPattern("Operaciones gravadas:\\s*100(?:\\.0+)?(?=\\s|$)");
            assertThat(contenido).containsPattern("Operaciones exoneradas:\\s*100(?:\\.0+)?(?=\\s|$)");
            assertThat(contenido).containsPattern("Operaciones inafectas:\\s*100(?:\\.0+)?(?=\\s|$)");
            assertThat(contenido).containsPattern("IGV:\\s*18(?:\\.0+)?(?=\\s|$)");
            assertThat(contenido).containsPattern("Importe Total:\\s*PEN\\s+318(?:\\.0+)?(?=\\s|$)");
            assertThat(contenido).doesNotContainIgnoringCase("Otros cargos");
        } finally {
            reader.close();
        }
    }

    private void verificarDevolucionConRedondeo(
            String token, String cliente, String almacen, List<String> ids,
            List<Map<String, Object>> items) throws Exception {
        // Venta independiente: las notas monetarias anteriores no afectan sus saldos.
        cambiarAfectacion(token, ids.get(0), "GRAVADO");
        JsonNode venta = enviar(token, "/api/venta/registrar", Map.of(
                "clienteId", cliente, "moneda", "PEN", "formaPago", "CONTADO",
                "items", items), 201);
        verificarImportes(venta, "importeTotalOriginal");
        String ventaId = venta.path("id").asText();
        String facturaId = venta.path("factura").path("id").asText();
        JsonNode factura = consultar(token, "/api/comprobante/buscar/" + facturaId);
        verificarImportes(factura, "importeTotal");
        cambiarAfectacion(token, ids.get(0), "EXONERADO");

        List<Map<String, Object>> lineasLogistica = new ArrayList<>();
        for (JsonNode detalle : venta.path("detalles")) {
            lineasLogistica.add(Map.of("detalleVentaId", detalle.path("id").asText(),
                    "cantidad", BigDecimal.ONE));
        }
        assertThat(lineasLogistica).hasSize(3);
        enviar(token, "/api/gre/registrar", Map.ofEntries(
                Map.entry("ventaId", ventaId), Map.entry("almacenOrigenId", almacen),
                Map.entry("modalidadTransporte", "PRIVADO"), Map.entry("placaVehiculo", "ABC-123"),
                Map.entry("conductorDni", "12345678"), Map.entry("conductorNombre", "Chofer Uno"),
                Map.entry("conductorLicencia", "Q12345678"), Map.entry("ubigeoLlegada", "150101"),
                Map.entry("direccionLlegada", "Av. Cliente 456"), Map.entry("observaciones", "Prueba tributaria"),
                Map.entry("detalles", lineasLogistica)), 201);
        JsonNode devolucion = enviar(token, "/api/devolucion/registrar", Map.of(
                "ventaId", ventaId, "almacenId", almacen, "motivo", "Producto con falla",
                "observaciones", "Prueba de redondeo", "detalles", lineasLogistica), 201);
        String devolucionId = devolucion.path("id").asText();

        String[] cantidades = {"0.333", "0.333", "0.334"};
        String[] bases = {"33.30", "33.30", "33.40"};
        String[] impuestos = {"5.99", "5.99", "6.02"};
        String[] totales = {"105.89", "105.89", "106.22"};
        BigDecimal totalAcumulado = BigDecimal.ZERO;
        BigDecimal igvAcumulado = BigDecimal.ZERO;
        for (int i = 0; i < cantidades.length; i++) {
            List<Map<String, Object>> ajustes = new ArrayList<>();
            for (JsonNode detalle : factura.path("detalles")) {
                ajustes.add(Map.of("detalleFacturaId", detalle.path("id").asText(),
                        "cantidad", new BigDecimal(cantidades[i])));
            }
            JsonNode nota = enviar(token, "/api/comprobante/notaCredito", Map.of(
                    "facturaId", facturaId, "motivo", "DEVOLUCION", "devolucionId", devolucionId,
                    "detalles", ajustes), 201);
            verificarNota(nota, bases[i], impuestos[i], totales[i]);
            for (JsonNode detalle : nota.path("detalles")) {
                assertThat(detalle.path("cantidad").decimalValue()).isEqualByComparingTo(cantidades[i]);
            }
            totalAcumulado = totalAcumulado.add(nota.path("importeTotal").decimalValue());
            igvAcumulado = igvAcumulado.add(nota.path("igv").decimalValue());
        }
        assertThat(totalAcumulado).isEqualByComparingTo("318.00");
        assertThat(igvAcumulado).isEqualByComparingTo("18.00");
        // No puede acreditarse una cantidad ya acreditada en su totalidad.
        enviar(token, "/api/comprobante/notaCredito", Map.of(
                "facturaId", facturaId, "motivo", "DEVOLUCION", "devolucionId", devolucionId,
                "detalles", List.of(Map.of("detalleFacturaId", factura.path("detalles").get(0).path("id").asText(),
                        "cantidad", new BigDecimal("0.001")))), 400);
        JsonNode historica = consultar(token, "/api/comprobante/buscar/" + facturaId);
        verificarImportes(historica, "importeTotal");
        assertThat(historica.path("detalles")).isEqualTo(factura.path("detalles"));
    }

    private void verificarNota(JsonNode nota, String baseLinea, String igvGravado, String total) {
        assertThat(nota.has("otrosCargos")).isFalse();
        BigDecimal base = new BigDecimal(baseLinea);
        BigDecimal impuesto = new BigDecimal(igvGravado);
        assertThat(nota.path("subtotal").decimalValue()).isEqualByComparingTo(base.multiply(BigDecimal.valueOf(3)));
        assertThat(nota.path("igv").decimalValue()).isEqualByComparingTo(impuesto);
        assertThat(nota.path("importeTotal").decimalValue()).isEqualByComparingTo(total);
        assertThat(nota.path("detalles").size()).isEqualTo(3);
        Set<String> codigos = new HashSet<>();
        for (JsonNode detalle : nota.path("detalles")) {
            String codigo = detalle.path("tipoAfeccion").asText();
            assertThat(codigos.add(codigo)).isTrue();
            BigDecimal igvEsperado = "10".equals(codigo) ? impuesto : BigDecimal.ZERO;
            assertThat(detalle.path("igv").isNumber()).isTrue();
            assertThat(detalle.path("igv").decimalValue()).isEqualByComparingTo(igvEsperado);
            assertThat(detalle.path("total").decimalValue()).isEqualByComparingTo(base.add(igvEsperado));
        }
        assertThat(codigos).containsExactlyInAnyOrder("10", "20", "30");
    }

    private long correlativo(UUID sucursal, String tipo) {
        return series.findBySucursalIdAndTipoDocumentoAndEstadoTrue(sucursal, tipo).getFirst().getUltimoCorrelativo();
    }

    private void verificarImportes(JsonNode documento, String campoTotal) {
        assertThat(documento.path("subtotal").decimalValue()).isEqualByComparingTo("300.00");
        assertThat(documento.path("igv").decimalValue()).isEqualByComparingTo("18.00");
        assertThat(documento.path(campoTotal).decimalValue()).isEqualByComparingTo("318.00");
        assertThat(documento.has("otrosCargos")).isFalse();
        Map<String, java.math.BigDecimal> impuestos = new HashMap<>();
        for (JsonNode detalle : documento.path("detalles")) {
            impuestos.put(detalle.path("tipoAfeccion").asText(), detalle.path("igv").decimalValue());
        }
        assertThat(impuestos).containsOnlyKeys("10", "20", "30");
        assertThat(impuestos.get("10")).isEqualByComparingTo("18.00");
        assertThat(impuestos.get("20")).isEqualByComparingTo("0.00");
        assertThat(impuestos.get("30")).isEqualByComparingTo("0.00");
    }
    private void cambiarAfectacion(String token, String id, String afectacion) throws Exception {
        mvc.perform(patch("/api/producto/actualizar").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("id", id, "tipoAfectacionIgv", afectacion))))
                .andExpect(status().isOk());
    }
    private JsonNode enviar(String token, String ruta, Object body, int esperado) throws Exception {
        String respuesta = mvc.perform(post(ruta).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)))
                .andExpect(status().is(esperado)).andReturn().getResponse().getContentAsString();
        return respuesta.isBlank() ? mapper.nullNode() : mapper.readTree(respuesta);
    }
    private JsonNode consultar(String token, String ruta) throws Exception {
        return mapper.readTree(mvc.perform(get(ruta).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }
    private JsonNode buscar(String token, String ruta, String campo, String valor) throws Exception {
        for (JsonNode n : consultar(token, ruta)) if (valor.equals(n.path(campo).asText())) return n;
        throw new AssertionError("No encontrado: " + valor);
    }
}
