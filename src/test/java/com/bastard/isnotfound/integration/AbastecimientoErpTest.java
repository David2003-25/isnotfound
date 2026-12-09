package com.bastard.isnotfound.integration;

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
class AbastecimientoErpTest {
    @Autowired private MockMvc mvc;
    @Autowired private SucursalRepository sucursales;
    @Value("${inicial.admin.correo}") private String correo;
    @Value("${inicial.admin.password}") private String password;
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void debeExigirAfectacionTributariaAlRegistrarProducto() throws Exception {
        String token = iniciarSesion();
        String sufijo = sufijo();
        Map<String, Object> producto = datosProducto(token, sufijo);
        enviar(token, "/api/producto/registrar", producto, 400);
        producto.put("tipoAfectacionIgv", "GRAVADO");
        JsonNode creado = enviar(token, "/api/producto/registrar", producto, 201);
        assertThat(creado.path("id").asText()).isNotBlank();
    }

    @Test
    void debeRegistrarAbastecimientoConDescuentoSinImpuestos() throws Exception {
        String token = iniciarSesion();
        String sufijo = sufijo();
        Map<String, Object> datos = datosProducto(token, sufijo);
        // Aunque el producto esté gravado para ventas, el abastecimiento no aplica IGV.
        datos.put("tipoAfectacionIgv", "GRAVADO");
        String producto = enviar(token, "/api/producto/registrar", datos, 201).path("id").asText();
        UUID sucursal = sucursales.findAll().get(0).getId();
        String codigoAlmacen = "AB" + sufijo;
        enviar(token, "/api/almacen/registrar", Map.of("sucursalId", sucursal,
                "codigo", codigoAlmacen, "ubicacion", "Av. Prueba", "ubigeo", "150101",
                "departamento", "Lima", "provincia", "Lima", "distrito", "Lima"), 204);
        String almacen = buscar(token, "/api/almacen/listarActivos", "codigo", codigoAlmacen).path("id").asText();
        String ruc = "20" + String.format("%09d", Math.floorMod(UUID.randomUUID().hashCode(), 1000000000));
        enviar(token, "/api/proveedor/registrar", Map.of("tipoDocumento", "RUC", "numeroDocumento", ruc,
                "razonSocial", "Proveedor " + sufijo, "nombreComercial", "AB " + sufijo,
                "correoElectronico", sufijo + "@test.com", "telefono", "999888777",
                "pais", "Perú", "direccion", "Av. Prueba", "contacto", "Prueba"), 204);
        String proveedor = buscar(token, "/api/proveedor/listarActivos", "numeroDocumento", ruc).path("id").asText();
        String pp = enviar(token, "/api/producto-proveedor/asociar", Map.of("productoId", producto,
                "proveedorId", proveedor, "codigoProveedor", "AB-" + sufijo,
                "precioReferencial", 50, "moneda", "PEN"), 201).path("id").asText();

        Map<String, Object> linea = Map.of("productoProveedorId", pp, "cantidad", 10,
                "precioUnitario", 50, "descuento", 25);
        verificarStock(token, producto, "0");
        JsonNode pedido = enviar(token, "/api/pedido/registrar", Map.of("proveedorId", proveedor,
                "moneda", "PEN", "fechaEstimada", LocalDate.now(ZoneId.of("America/Lima")).plusDays(5).toString(),
                "items", List.of(linea)), 201);
        verificarImportes(pedido);
        assertThat(pedido.path("estado").asText()).isEqualTo("REGISTRADO");
        verificarStock(token, producto, "0");

        String pedidoId = pedido.path("id").asText();
        Map<String, Object> lineaCompra = new HashMap<>(linea);
        lineaCompra.put("distribuciones", List.of(Map.of("almacenId", almacen, "cantidad", 10)));
        JsonNode pedidosAntes = consultar(token, "/api/pedido/listarPorProveedor/" + proveedor);
        JsonNode comprasAntes = consultar(token, "/api/compra/listarPorProveedor/" + proveedor);
        for (Map<String, Integer> importeInvalido : List.of(Map.of("cantidad", 0), Map.of("precioUnitario", -1),
                Map.of("descuento", -1), Map.of("descuento", 501))) {
            Map<String, Object> pedidoInvalido = new HashMap<>(linea);
            pedidoInvalido.putAll(importeInvalido);
            enviar(token, "/api/pedido/registrar", Map.of("proveedorId", proveedor, "moneda", "PEN",
                    "items", List.of(pedidoInvalido)), 400);
            Map<String, Object> compraInvalida = new HashMap<>(lineaCompra);
            compraInvalida.putAll(importeInvalido);
            enviar(token, "/api/compra/registrar", Map.of("pedidoId", pedidoId, "proveedorId", proveedor,
                    "moneda", "PEN", "items", List.of(compraInvalida)), 400);
        }
        assertThat(consultar(token, "/api/pedido/listarPorProveedor/" + proveedor)).isEqualTo(pedidosAntes);
        assertThat(consultar(token, "/api/compra/listarPorProveedor/" + proveedor)).isEqualTo(comprasAntes);
        verificarStock(token, producto, "0");

        Map<String, Object> solicitud = Map.of("pedidoId", pedidoId, "proveedorId", proveedor,
                "moneda", "PEN", "items", List.of(lineaCompra));
        JsonNode compra = enviar(token, "/api/compra/registrar", solicitud, 201);
        verificarImportes(compra);
        assertThat(compra.path("pedidoId").asText()).isEqualTo(pedidoId);
        JsonNode stockAlmacen = buscar(token, "/api/inventario/stock/almacen/" + almacen, "productoId", producto);
        verificarMonto(stockAlmacen, "stockFisico", "10");
        verificarStock(token, producto, "10");
        assertThat(consultar(token, "/api/pedido/buscar/" + pedidoId).path("estado").asText())
                .isEqualTo("ATENDIDO");
        enviar(token, "/api/compra/registrar", solicitud, 400);
        verificarStock(token, producto, "10");

        JsonNode compraDirecta = enviar(token, "/api/compra/registrar", Map.of("proveedorId", proveedor,
                "moneda", "PEN", "items", List.of(lineaCompra)), 201);
        verificarImportes(compraDirecta);
        assertThat(compraDirecta.hasNonNull("pedidoId")).isFalse();
        verificarStock(token, producto, "20");
    }

    private String iniciarSesion() throws Exception {
        return mapper.readTree(mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("correo", correo, "passwordPlano", password))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .path("tokenAcceso").asText();
    }

    private String sufijo() {
        return UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
    }

    private Map<String, Object> datosProducto(String token, String sufijo) throws Exception {
        String categoria = "Abastecimiento " + sufijo;
        enviar(token, "/api/categoria/registrar", Map.of("nombre", categoria, "descripcion", "Prueba"), 204);
        int cat = buscar(token, "/api/categoria/listarActivas", "nombre", categoria).path("id").asInt();
        int unidad = enviar(token, "/api/unidad-medida/registrar", Map.of("nombre", "Unidad AB " + sufijo,
                "codigo", "A" + sufijo), 201).path("id").asInt();
        return new HashMap<>(Map.of("categoriaId", cat, "unidadMedidaId", unidad,
                "nombre", "Producto AB " + sufijo, "codigoProducto", "AB" + sufijo,
                "pesoUnitario", 1, "precioUnitarioVenta", 100, "stockMinimo", 0));
    }

    private void verificarImportes(JsonNode documento) {
        verificarMonto(documento, "subtotal", "500.00");
        verificarMonto(documento, "descuentos", "25.00");
        verificarAusenciaDeCamposTributarios(documento);
        verificarMonto(documento, "importeTotal", "475.00");
        assertThat(documento.path("detalles").size()).isEqualTo(1);
        verificarMonto(documento.path("detalles").get(0), "total", "475.00");
        verificarMonto(documento.path("detalles").get(0), "descuento", "25.00");
        verificarAusenciaDeCamposTributarios(documento.path("detalles").get(0));
    }

    private void verificarAusenciaDeCamposTributarios(JsonNode nodo) {
        assertThat(nodo.has("tasaImpuesto")).isFalse();
        assertThat(nodo.has("igv")).isFalse();
        assertThat(nodo.has("otrosCargos")).isFalse();
    }

    private void verificarStock(String token, String producto, String esperado) throws Exception {
        JsonNode datos = consultar(token, "/api/producto/buscar/" + producto);
        verificarMonto(datos, "stockFisico", esperado);
        verificarMonto(datos, "stockDisponible", esperado);
        verificarMonto(datos, "stockReservado", "0");
        verificarMonto(datos, "stockRevision", "0");
    }

    private void verificarMonto(JsonNode nodo, String campo, String esperado) {
        assertThat(nodo.path(campo).isNumber()).as("Campo numérico %s", campo).isTrue();
        assertThat(nodo.path(campo).decimalValue()).as(campo).isEqualByComparingTo(new BigDecimal(esperado));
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
