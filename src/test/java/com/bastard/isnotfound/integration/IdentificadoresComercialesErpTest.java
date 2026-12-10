package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.repository.auditoria.AuditoriaEventoRepository;
import com.bastard.isnotfound.repository.compras.ProveedorRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.ventas.ClienteRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class IdentificadoresComercialesErpTest extends PostgresTestBase {

    @Autowired private MockMvc mvc;
    @Autowired private ClienteRepository clientes;
    @Autowired private ProveedorRepository proveedores;
    @Autowired private AlmacenRepository almacenes;
    @Autowired private AuditoriaEventoRepository auditoria;
    @Autowired private TransactionTemplate transacciones;

    @Value("${inicial.admin.correo}") private String correo;
    @Value("${inicial.admin.password}") private String clave;

    private final ObjectMapper json = new ObjectMapper();
    private String token;

    @BeforeEach
    void iniciarSesion() throws Exception {
        token = cuerpo(enviar(post("/api/auth/login"), Map.of("correo", correo, "passwordPlano", clave))
                .andExpect(status().isOk())).path("tokenAcceso").asText();
    }

    @Test
    void corrigeRucDeClienteSinOperacionesYRegistraSoloElCambioReal() throws Exception {
        String anterior = ruc();
        String nuevo = ruc();
        String duplicado = ruc();
        UUID id = cliente(anterior);
        cliente(duplicado);

        actualizar("cliente", id, "ruc", "ABC45678901").andExpect(status().isBadRequest());
        actualizar("cliente", id, "ruc", "1234567890").andExpect(status().isBadRequest());
        actualizar("cliente", id, "ruc", "").andExpect(status().isBadRequest());
        actualizar("cliente", id, "ruc", duplicado).andExpect(status().isConflict());
        actualizar("cliente", id, "ruc", nuevo).andExpect(status().isNoContent());
        actualizar("cliente", id, "ruc", nuevo).andExpect(status().isNoContent());
        enviar(patch("/api/cliente/actualizar"), json.createObjectNode().put("id", id.toString()).putNull("ruc"))
                .andExpect(status().isNoContent());
        enviar(patch("/api/cliente/actualizar"), Map.of("id", id, "direccion", "Nueva dirección"))
                .andExpect(status().isNoContent());
        assertThat(clientes.findByRuc(nuevo).orElseThrow().getId()).isEqualTo(id);
        assertThat(clientes.findByRuc(anterior)).isEmpty();
        assertThat(auditoria.findByEntidadAndEntidadIdOrderByFechaDesc("Cliente", id.toString()))
                .filteredOn(evento -> evento.getDescripcion().contains(anterior + " -> " + nuevo)).hasSize(1);
    }

    @Test
    void conservaRucConProformaCanceladaYElCodigoHistoricoDelProducto() throws Exception {
        String ruc = ruc();
        UUID id = cliente(ruc);
        String codigoAnterior = codigo();
        UUID producto = producto(codigoAnterior);
        UUID proforma = identificar(cuerpo(enviar(post("/api/proforma/crear"), proforma(id, producto))
                .andExpect(status().isCreated())));
        enviar(patch("/api/proforma/cancelar/" + proforma), null).andExpect(status().isNoContent());
        actualizar("cliente", id, "ruc", ruc()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No se puede modificar el RUC porque el cliente tiene documentos comerciales asociados."));
        enviar(patch("/api/cliente/actualizar"), Map.of("id", id, "ruc", ruc, "direccion", "Dirección actualizada"))
                .andExpect(status().isNoContent());
        assertThat(clientes.findById(id).orElseThrow().getRuc()).isEqualTo(ruc);

        String nuevo = codigo();
        actualizar("producto", producto, "codigoProducto", nuevo).andExpect(status().isOk());
        enviar(get("/api/proforma/buscar/" + proforma), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.detalles[0].productoCodigo").value(codigoAnterior));
        assertThat(auditoria.findByEntidadAndEntidadIdOrderByFechaDesc("Producto", producto.toString()))
                .anyMatch(evento -> evento.getDescripcion().contains(codigoAnterior + " -> " + nuevo));
    }

    @Test
    void corrigeDocumentosDeProveedorPorTipoYConservaDocumentosExtranjeros() throws Exception {
        String ruc = ruc();
        UUID local = proveedor("RUC", ruc);
        UUID extranjero = proveedor("PASAPORTE", "XX-" + codigo());
        proveedor("PASAPORTE", "EXTRANJERO-OTRO");
        actualizar("proveedor", extranjero, "numeroDocumento", " EXTRANJERO-OTRO ").andExpect(status().isConflict());
        actualizar("proveedor", extranjero, "numeroDocumento", " ").andExpect(status().isBadRequest());
        actualizar("proveedor", local, "numeroDocumento", "PAS-125").andExpect(status().isBadRequest());
        actualizar("proveedor", extranjero, "numeroDocumento", ruc).andExpect(status().isNoContent());
        actualizar("proveedor", extranjero, "numeroDocumento", "  PX-a7  ").andExpect(status().isNoContent());
        assertThat(proveedores.findById(extranjero).orElseThrow().getNumeroDocumento()).isEqualTo("PX-a7");
        assertThat(proveedores.findById(local).orElseThrow().getNumeroDocumento()).isEqualTo(ruc);
        assertThat(auditoria.findByEntidadAndEntidadIdOrderByFechaDesc("Proveedor", extranjero.toString()))
                .anyMatch(evento -> evento.getDescripcion().contains(ruc + " -> PX-a7"));
    }

    @Test
    void pedidoCanceladoImpideCambiarDocumentoInclusoSiElCuerpoIncluyeOtroTipo() throws Exception {
        String ruc = ruc();
        UUID proveedor = proveedor("RUC", ruc);
        UUID item = asociar(producto(codigo()), proveedor);
        UUID pedido = identificar(cuerpo(enviar(post("/api/pedido/registrar"), pedido(proveedor, item))
                .andExpect(status().isCreated())));
        enviar(patch("/api/pedido/cancelar/" + pedido), null).andExpect(status().isNoContent());

        enviar(patch("/api/proveedor/actualizar"),
                Map.of("id", proveedor, "tipoDocumento", "PASAPORTE", "numeroDocumento", ruc()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("No se puede modificar el documento porque el proveedor tiene documentos comerciales asociados."));
        enviar(patch("/api/proveedor/actualizar"),
                Map.of("id", proveedor, "tipoDocumento", "PASAPORTE", "numeroDocumento", ruc, "contacto", "Nuevo contacto"))
                .andExpect(status().isNoContent());
        var persistido = proveedores.findById(proveedor).orElseThrow();
        assertThat(persistido.getTipoDocumento()).isEqualTo("RUC");
        assertThat(persistido.getNumeroDocumento()).isEqualTo(ruc);
        assertThat(persistido.getContacto()).isEqualTo("Nuevo contacto");
    }

    @Test
    void unaCompraDirectaYUnaVentaSinProformaBloqueanLasCorrecciones() throws Exception {
        UUID proveedor = proveedor("RUC", ruc());
        UUID cliente = cliente(ruc());
        UUID producto = producto(codigo());
        UUID asociacion = asociar(producto, proveedor);
        String codigoAlmacen = codigo();
        UUID sucursal = UUID.fromString(cuerpo(enviar(get("/api/auth/me"), null).andExpect(status().isOk()))
                .path("sucursalId").asText());
        enviar(post("/api/almacen/registrar"), Map.of("codigo", codigoAlmacen)).andExpect(status().isNoContent());
        UUID almacen = almacenes.findBySucursalIdAndCodigo(sucursal, codigoAlmacen).orElseThrow().getId();

        enviar(post("/api/compra/registrar"), Map.of("proveedorId", proveedor, "moneda", "PEN", "items", List.of(
                Map.of("productoProveedorId", asociacion, "cantidad", 1, "precioUnitario", 10,
                        "distribuciones", List.of(Map.of("almacenId", almacen, "cantidad", 1))))))
                .andExpect(status().isCreated());
        enviar(post("/api/venta/registrar"), Map.of("clienteId", cliente, "moneda", "PEN", "formaPago", "CONTADO",
                "items", List.of(Map.of("productoId", producto, "cantidad", 1, "precioUnitario", 10))))
                .andExpect(status().isCreated());
        actualizar("proveedor", proveedor, "numeroDocumento", ruc()).andExpect(status().isBadRequest());
        actualizar("cliente", cliente, "ruc", ruc()).andExpect(status().isBadRequest());
        actualizar("producto", producto, "codigoProducto", codigo()).andExpect(status().isOk())
                .andExpect(jsonPath("$.stockFisico").value(1))
                .andExpect(jsonPath("$.stockReservado").value(1));
    }

    @Test
    void escriturasConcurrentesDeCodigoConservanLaUnicidad() throws Exception {
        String codigoPrimero = codigo();
        UUID primero = producto(codigoPrimero);
        UUID segundo = producto(codigo());
        String destino = codigo();
        actualizar("producto", segundo, "codigoProducto", "").andExpect(status().isBadRequest());
        actualizar("producto", segundo, "codigoProducto", "123456789").andExpect(status().isBadRequest());
        actualizar("producto", segundo, "codigoProducto", codigoPrimero).andExpect(status().isConflict());
        actualizar("producto", primero, "codigoProducto", codigoPrimero).andExpect(status().isOk());
        CountDownLatch listos = new CountDownLatch(2);
        CountDownLatch comenzar = new CountDownLatch(1);
        try (var hilos = Executors.newFixedThreadPool(2)) {
            Callable<Integer> cambioPrimero = cambioConcurrente(primero, destino.toLowerCase(java.util.Locale.ROOT), listos, comenzar);
            var a = hilos.submit(cambioPrimero);
            var b = hilos.submit(cambioConcurrente(segundo, destino, listos, comenzar));
            assertThat(listos.await(10, TimeUnit.SECONDS)).isTrue();
            comenzar.countDown();
            assertThat(List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS))).containsExactlyInAnyOrder(200, 409);
        }
    }

    @Test
    void usaLaMismaIdentidadEnRegistroConcurrenteDeDocumentosYCambios() throws Exception {
        UUID producto = producto(codigo());
        String rucCliente = ruc();
        UUID idCliente = cliente(rucCliente);
        confirmarDocumentoAntesDeCorregir(
                "/api/proforma/crear", proforma(idCliente, producto),
                "/api/cliente/actualizar", Map.of("id", idCliente, "ruc", ruc()));
        assertThat(clientes.findById(idCliente).orElseThrow().getRuc()).isEqualTo(rucCliente);

        String rucProveedor = ruc();
        UUID idProveedor = proveedor("RUC", rucProveedor);
        UUID asociacion = asociar(producto, idProveedor);
        confirmarDocumentoAntesDeCorregir(
                "/api/pedido/registrar", pedido(idProveedor, asociacion),
                "/api/proveedor/actualizar", Map.of("id", idProveedor, "numeroDocumento", ruc()));
        assertThat(proveedores.findById(idProveedor).orElseThrow().getNumeroDocumento()).isEqualTo(rucProveedor);
    }

    private void confirmarDocumentoAntesDeCorregir(
            String alta, Object documento, String edicion, Object cambio) throws Exception {
        CountDownLatch documentoPendiente = new CountDownLatch(1);
        CountDownLatch terminarDocumento = new CountDownLatch(1);
        CountDownLatch iniciaCorreccion = new CountDownLatch(1);
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var registro = hilos.submit(() -> transacciones.executeWithoutResult(estado -> {
                try {
                    enviar(post(alta), documento).andExpect(status().isCreated());
                    documentoPendiente.countDown();
                    assertThat(terminarDocumento.await(10, TimeUnit.SECONDS)).isTrue();
                } catch (Exception error) {
                    throw new IllegalStateException(error);
                }
            }));
            try {
                assertThat(documentoPendiente.await(10, TimeUnit.SECONDS)).isTrue();
                var correccion = hilos.submit(() -> {
                    iniciaCorreccion.countDown();
                    return enviar(patch(edicion), cambio).andReturn().getResponse().getStatus();
                });
                assertThat(iniciaCorreccion.await(10, TimeUnit.SECONDS)).isTrue();
                assertThatThrownBy(() -> correccion.get(600, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
                terminarDocumento.countDown();
                registro.get(10, TimeUnit.SECONDS);
                assertThat(correccion.get(10, TimeUnit.SECONDS)).isEqualTo(400);
            } finally {
                terminarDocumento.countDown();
            }
        }
    }

    private Callable<Integer> cambioConcurrente(UUID id, String codigo, CountDownLatch listos, CountDownLatch comenzar) {
        return () -> {
            listos.countDown();
            assertThat(comenzar.await(10, TimeUnit.SECONDS)).isTrue();
            return actualizar("producto", id, "codigoProducto", codigo).andReturn().getResponse().getStatus();
        };
    }

    private UUID cliente(String ruc) throws Exception {
        enviar(post("/api/cliente/registrar"), Map.of("razonSocial", "Cliente " + ruc, "ruc", ruc))
                .andExpect(status().isNoContent());
        return clientes.findByRuc(ruc).orElseThrow().getId();
    }

    private UUID proveedor(String tipo, String documento) throws Exception {
        enviar(post("/api/proveedor/registrar"),
                Map.of("razonSocial", "Proveedor " + documento, "tipoDocumento", tipo, "numeroDocumento", documento))
                .andExpect(status().isNoContent());
        return proveedores.findByTipoDocumentoAndNumeroDocumento(tipo, documento).orElseThrow().getId();
    }

    private UUID producto(String codigo) throws Exception {
        enviar(post("/api/categoria/registrar"), Map.of("nombre", codigo)).andExpect(status().isNoContent());
        JsonNode categorias = cuerpo(enviar(get("/api/categoria/listarActivas"), null).andExpect(status().isOk()));
        int categoria = 0;
        for (JsonNode candidata : categorias) {
            if (codigo.equals(candidata.path("nombre").asText())) {
                categoria = candidata.path("id").asInt();
                break;
            }
        }
        assertThat(categoria).isPositive();
        int unidad = cuerpo(enviar(post("/api/unidad-medida/registrar"), Map.of("nombre", codigo, "codigo", codigo))
                .andExpect(status().isCreated())).path("id").asInt();
        return identificar(cuerpo(enviar(post("/api/producto/registrar"), Map.of("categoriaId", categoria,
                "unidadMedidaId", unidad, "nombre", "Producto " + codigo, "codigoProducto", codigo,
                "tipoAfectacionIgv", "GRAVADO", "precioUnitarioVenta", 10)).andExpect(status().isCreated())));
    }

    private UUID asociar(UUID producto, UUID proveedor) throws Exception {
        return identificar(cuerpo(enviar(post("/api/producto-proveedor/asociar"),
                Map.of("productoId", producto, "proveedorId", proveedor, "precioReferencial", 10, "moneda", "PEN"))
                .andExpect(status().isCreated())));
    }

    private Map<String, Object> proforma(UUID cliente, UUID producto) {
        return Map.of("clienteId", cliente, "moneda", "PEN",
                "items", List.of(Map.of("productoId", producto, "cantidad", 1, "precioUnitario", 10)));
    }

    private Map<String, Object> pedido(UUID proveedor, UUID item) {
        return Map.of("proveedorId", proveedor, "moneda", "PEN",
                "items", List.of(Map.of("productoProveedorId", item, "cantidad", 1, "precioUnitario", 10)));
    }

    private static String codigo() {
        return "V" + UUID.randomUUID().toString().substring(0, 7).toUpperCase(java.util.Locale.ROOT);
    }

    private static String ruc() {
        return "02%09d".formatted(Math.floorMod(UUID.randomUUID().hashCode(), 1_000_000_000));
    }

    private static UUID identificar(JsonNode respuesta) {
        return UUID.fromString(respuesta.path("id").asText());
    }

    private ResultActions actualizar(String recurso, UUID id, String campo, String valor) throws Exception {
        return enviar(patch("/api/" + recurso + "/actualizar"), Map.of("id", id, campo, valor));
    }

    private ResultActions enviar(MockHttpServletRequestBuilder solicitud, Object datos) throws Exception {
        if (token != null) {
            solicitud.header("Authorization", "Bearer " + token);
        }
        if (datos != null) {
            solicitud.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(datos));
        }
        return mvc.perform(solicitud);
    }

    private JsonNode cuerpo(ResultActions resultado) throws Exception {
        return json.readTree(resultado.andReturn().getResponse().getContentAsString());
    }
}
