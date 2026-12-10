package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.dto.empresa.request.ActualizarSucursalRequest;
import com.bastard.isnotfound.dto.empresa.request.CrearSerieRequest;
import com.bastard.isnotfound.dto.empresa.request.CrearSucursalRequest;
import com.bastard.isnotfound.dto.inventario.request.CrearAlmacenRequest;
import com.bastard.isnotfound.dto.notificaciones.request.EmitirNotificacionRequest;
import com.bastard.isnotfound.dto.seguridad.request.ActualizarPasswordRequest;
import com.bastard.isnotfound.dto.seguridad.request.ActualizarRolRequest;
import com.bastard.isnotfound.dto.seguridad.request.ActualizarUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearRolRequest;
import com.bastard.isnotfound.dto.seguridad.request.CrearUsuarioRequest;
import com.bastard.isnotfound.dto.seguridad.request.InicioSesionRequest;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.model.empresa.Empresa;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.inventario.Almacen;
import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.repository.seguridad.RolRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.empresa.SerieService;
import com.bastard.isnotfound.service.seguridad.AuthService;
import com.bastard.isnotfound.service.seguridad.PoliticaPrivilegiosService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdministracionMultisucursalErpTest extends PostgresTestBase {
    private static final String CLAVE = "PruebasV7-Segura!";
    private static final AtomicInteger NUMERO_EMPRESA = new AtomicInteger();
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();

    @Autowired private MockMvc mvc;
    @Autowired private EmpresaRepository empresas;
    @Autowired private SucursalRepository sucursales;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private RolRepository roles;
    @Autowired private ModuloRepository modulos;
    @Autowired private AlmacenRepository almacenes;
    @Autowired private SerieRepository series;
    @Autowired private PoliticaPrivilegiosService privilegios;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthService authService;
    @Autowired private SerieService serieService;
    @Autowired private TransactionTemplate transacciones;

    private Empresa empresa;
    private Sucursal a;
    private Sucursal b;
    private Sucursal externa;
    private Usuario admin;
    private String tokenAdmin;
    private String hash;

    @BeforeEach
    void preparar() throws Exception {
        hash = passwordEncoder.encode(CLAVE);
        empresa = empresaDePrueba();
        a = sucursal(empresa, "0000", true);
        b = sucursal(empresa, "0001", true);
        externa = sucursal(empresaDePrueba(), "0001", true);
        admin = usuario(a, rol(false));
        tokenAdmin = login(admin, a);
    }

    @Test
    void autoridadesDeSucursalDistinguenAdministracionYOperacion() throws Exception {
        String empresaToken = login(usuario(a, rol(false, "EMPRESA")), a);
        String usuariosToken = login(usuario(a, rol(false, "USUARIOS")), a);
        String ventasToken = login(usuario(a, rol(false, "VENTAS")), a);
        String ruta = "/api/sucursal";

        consultar(empresaToken, get(ruta + "/listarTodo")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItems(a.getId().toString(), b.getId().toString())))
                .andExpect(jsonPath("$", hasSize(2)));
        consultar(usuariosToken, get(ruta + "/listarTodo")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        consultar(usuariosToken, get(ruta + "/buscar/" + b.getId())).andExpect(status().isOk());
        consultar(usuariosToken, get(ruta + "/listarPorEmpresa/" + empresa.getId())).andExpect(status().isOk());
        consultar(usuariosToken, get(ruta + "/listarActivas")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        consultar(usuariosToken, get(ruta + "/buscar/" + externa.getId())).andExpect(status().isNotFound());
        consultar(usuariosToken, get(ruta + "/listarPorEmpresa/" + externa.getEmpresa().getId()))
                .andExpect(status().isNotFound());
        consultar(ventasToken, get(ruta + "/listarActivas")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(a.getId().toString()));
        consultar(ventasToken, get(ruta + "/listarTodo")).andExpect(status().isForbidden());
        consultar(empresaToken, get("/api/usuario/listarTodo")).andExpect(status().isForbidden());
        mvc.perform(get(ruta + "/listarTodo")).andExpect(status().isUnauthorized());

        var solicitud = new CrearSucursalRequest(empresa.getId(), "0002", "Tercera", null, null, null, null, null, null, null);
        enviar(usuariosToken, post(ruta + "/registrar"), solicitud).andExpect(status().isForbidden());
        enviar(empresaToken, post(ruta + "/registrar"), solicitud).andExpect(status().isNoContent());
        UUID id = sucursales.findByEmpresaIdAndCodigoEstablecimiento(empresa.getId(), "0002").orElseThrow().getId();
        var edicion = new ActualizarSucursalRequest(id, "Editada", null, null, null, null, null, null, null, null);
        enviar(empresaToken, patch(ruta + "/actualizar"), edicion).andExpect(status().isNoContent());
        consultar(empresaToken, patch(ruta + "/desactivar/" + id)).andExpect(status().isNoContent());
        assertThat(sucursales.findById(id).orElseThrow().getEstado()).isFalse();
        consultar(empresaToken, patch(ruta + "/activar/" + id)).andExpect(status().isNoContent());
        assertThat(sucursales.findById(id).orElseThrow().getNombre()).isEqualTo("Editada");
    }

    @Test
    void editaCodigosDeSucursalYAlmacenConAlcanceV7() throws Exception {
        Usuario responsable = usuario(b, rol(false, "VENTAS"));
        String ventas = login(responsable, b);
        enviar(tokenAdmin, post("/api/serie/registrar"), new CrearSerieRequest(b.getId(), "FACTURA", codigoSerie(), 0L))
                .andExpect(status().isCreated());
        enviar(tokenAdmin, post("/api/almacen/registrar"), altaAlmacen(b.getId(), responsable.getId(), "PREVIO"))
                .andExpect(status().isNoContent());
        enviar(tokenAdmin, post("/api/almacen/registrar"), altaAlmacen(a.getId(), null, "EDITADO"))
                .andExpect(status().isNoContent());
        enviar(tokenAdmin, post("/api/almacen/registrar"), altaAlmacen(b.getId(), null, "DUPLICA"))
                .andExpect(status().isNoContent());
        enviar(tokenAdmin, post("/api/almacen/registrar"), altaAlmacen(b.getId(), null, "123456789"))
                .andExpect(status().isBadRequest());

        String sucursal = "/api/sucursal/actualizar";
        enviar(ventas, patch(sucursal), Map.of("id", b.getId(), "codigoEstablecimiento", "0042"))
                .andExpect(status().isForbidden());
        enviar(tokenAdmin, patch(sucursal), Map.of("id", externa.getId(), "codigoEstablecimiento", "0042"))
                .andExpect(status().isNotFound());
        enviar(tokenAdmin, patch(sucursal), Map.of("id", b.getId(), "codigoEstablecimiento", " "))
                .andExpect(status().isBadRequest());
        enviar(tokenAdmin, patch(sucursal), Map.of("id", b.getId(), "codigoEstablecimiento", "0000"))
                .andExpect(status().isConflict());
        enviar(tokenAdmin, patch(sucursal), Map.of("id", b.getId(), "codigoEstablecimiento", "0042",
                "empresaId", externa.getEmpresa().getId())).andExpect(status().isNoContent());
        enviar(tokenAdmin, patch(sucursal), Map.of("id", b.getId(), "codigoEstablecimiento", "0042"))
                .andExpect(status().isNoContent());
        consultar(tokenAdmin, get("/api/sucursal/buscar/" + b.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.codigoEstablecimiento").value("0042"))
                .andExpect(jsonPath("$.empresaId").value(empresa.getId().toString()));
        assertThat(usuarios.findByIdAndSucursalId(responsable.getId(), b.getId())).isPresent();
        assertThat(series.findBySucursalId(b.getId())).hasSize(1);

        UUID id = almacenes.findBySucursalIdAndCodigo(b.getId(), "PREVIO").orElseThrow().getId();
        String almacen = "/api/almacen/actualizar";
        enviar(tokenAdmin, patch(almacen), Map.of("id", id, "codigo", "duplicA")).andExpect(status().isConflict());
        enviar(tokenAdmin, patch(almacen), Map.of("id", id, "codigo", "")).andExpect(status().isBadRequest());
        enviar(tokenAdmin, patch(almacen), Map.of("id", id, "codigo", "editado ", "sucursalId", a.getId()))
                .andExpect(status().isNoContent());
        consultar(tokenAdmin, get("/api/almacen/administracion/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("EDITADO"))
                .andExpect(jsonPath("$.sucursalId").value(b.getId().toString()))
                .andExpect(jsonPath("$.responsableId").value(responsable.getId().toString()));
        consultar(tokenAdmin, get("/api/auditoria/listar").param("entidadId", id.toString()).param("accion", "ACTUALIZAR"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].descripcion").value(
                        org.hamcrest.Matchers.containsString("PREVIO -> EDITADO")));
        consultar(tokenAdmin, get("/api/auditoria/listar").param("entidadId", b.getId().toString()).param("accion", "ACTUALIZAR"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[*].descripcion").value(
                        hasItems(org.hamcrest.Matchers.containsString("0001 -> 0042"))));
    }

    @Test
    void delegacionCompruebaModulosPreviosYActualizaPermisosDeSesionesVigentes() throws Exception {
        Rol delegado = rol(true, "USUARIOS", "VENTAS");
        Rol compartido = rol(false, "VENTAS");
        Usuario operador = usuario(a, delegado);
        Usuario local = usuario(a, compartido);
        Usuario remoto = usuario(b, compartido);
        Usuario superior = usuario(b, rol(false, "USUARIOS", "EMPRESA"));
        String token = login(operador, a);
        String tokenLocal = login(local, a);
        String tokenRemoto = login(remoto, b);
        login(superior, b);
        String usuariosRuta = "/api/usuario";
        String rolesRuta = "/api/rol";

        consultar(token, get(usuariosRuta + "/buscar/" + superior.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        consultar(token, get(usuariosRuta + "/" + superior.getId() + "/sesiones")).andExpect(status().isForbidden());
        String sesion = cuerpo(consultar(tokenAdmin, get(usuariosRuta + "/" + superior.getId() + "/sesiones"))
                .andExpect(status().isOk())).get(0).get("id").asText();
        consultar(token, patch(usuariosRuta + "/sesiones/revocar/" + sesion)).andExpect(status().isForbidden());
        consultar(token, patch(usuariosRuta + "/desactivar/" + superior.getId())).andExpect(status().isForbidden());
        consultar(token, patch(usuariosRuta + "/activar/" + superior.getId())).andExpect(status().isForbidden());
        enviar(token, patch(usuariosRuta + "/cambiarContrasena/" + superior.getId()), new ActualizarPasswordRequest(CLAVE))
                .andExpect(status().isForbidden());
        enviar(token, patch(usuariosRuta + "/actualizar"), new ActualizarUsuarioRequest(
                superior.getId(), null, null, null, "cambio@test.com", compartido.getId())).andExpect(status().isForbidden());
        enviar(token, patch(rolesRuta + "/actualizar"),
                new ActualizarRolRequest(superior.getRol().getId(), "Reducido", ids("VENTAS"))).andExpect(status().isForbidden());
        enviar(token, patch(rolesRuta + "/actualizar"),
                new ActualizarRolRequest(delegado.getId(), delegado.getNombre(), ids("USUARIOS", "EMPRESA")))
                .andExpect(status().isForbidden());
        enviar(token, post(rolesRuta + "/registrar"), new CrearRolRequest("Excede delegacion", ids("EMPRESA")))
                .andExpect(status().isForbidden());
        enviar(token, post(rolesRuta + "/registrar"), new CrearRolRequest("Rol delegado", ids("VENTAS")))
                .andExpect(status().isCreated());
        UUID moduloVentas = ids("VENTAS").iterator().next();
        enviar(token, post(rolesRuta + "/registrar"), new CrearRolRequest("Modulos repetidos", List.of(moduloVentas, moduloVentas)))
                .andExpect(status().isBadRequest());
        enviar(token, post(rolesRuta + "/registrar"), new CrearRolRequest("Modulo inexistente", Set.of(UUID.randomUUID())))
                .andExpect(status().isBadRequest());
        enviar(token, patch(rolesRuta + "/actualizar"),
                new ActualizarRolRequest(compartido.getId(), compartido.getNombre(), ids("USUARIOS"))).andExpect(status().isOk());

        for (String vigente : List.of(tokenLocal, tokenRemoto)) {
            consultar(vigente, get("/api/venta/listarTodo")).andExpect(status().isForbidden());
            consultar(vigente, get(usuariosRuta + "/listarTodo")).andExpect(status().isOk());
        }
        enviar(token, patch(usuariosRuta + "/actualizar"),
                new ActualizarUsuarioRequest(local.getId(), null, null, null, null, delegado.getId()))
                .andExpect(status().isNoContent());
        consultar(tokenLocal, get("/api/venta/listarTodo")).andExpect(status().isOk());
        enviar(token, patch(usuariosRuta + "/actualizar"),
                new ActualizarUsuarioRequest(local.getId(), null, null, b.getId(), null, null))
                .andExpect(status().isNoContent());
        consultar(tokenLocal, get("/api/auth/me")).andExpect(status().isUnauthorized());
        assertThat(usuarios.findByIdAndSucursalId(local.getId(), b.getId())).isPresent();
        login(local, b);
    }

    @Test
    void asignacionYBusquedaDeUsuariosExcluyenOtrasEmpresas() throws Exception {
        Rol rolLocal = rol(false, "VENTAS");
        Usuario ajeno = usuario(externa, rolLocal);
        UUID inactiva = sucursal(empresa, "0003", false).getId();
        String ruta = "/api/usuario";
        var alta = new CrearUsuarioRequest(b.getId(), "Multisucursal", "Prueba", correo(), CLAVE, rolLocal.getId());
        JsonNode creado = cuerpo(enviar(tokenAdmin, post(ruta + "/registrar"), alta).andExpect(status().isCreated())
                .andExpect(jsonPath("$.sucursalId").value(b.getId().toString())));
        UUID id = UUID.fromString(creado.get("id").asText());
        assertThat(usuarios.findByIdAndSucursalId(id, b.getId())).isPresent();
        consultar(tokenAdmin, get(ruta + "/listarPorSucursal/" + b.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()));
        consultar(tokenAdmin, get(ruta + "/listarConTexto").param("texto", alta.correo())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()));
        consultar(tokenAdmin, get(ruta + "/listarConTexto").param("texto", ajeno.getCorreo())).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        consultar(tokenAdmin, get(ruta + "/buscar/" + ajeno.getId())).andExpect(status().isNotFound());
        consultar(tokenAdmin, patch(ruta + "/desactivar/" + ajeno.getId())).andExpect(status().isNotFound());
        enviar(tokenAdmin, post(ruta + "/registrar"),
                new CrearUsuarioRequest(externa.getId(), "Ajeno", "Prueba", correo(), CLAVE, rolLocal.getId()))
                .andExpect(status().isNotFound());
        enviar(tokenAdmin, post(ruta + "/registrar"),
                new CrearUsuarioRequest(inactiva, "Inactivo", "Prueba", correo(), CLAVE, rolLocal.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void administracionDeSeriesYAlmacenesNoAmpliaLasConsultasOperativas() throws Exception {
        Usuario responsable = usuario(b, rol(false, "VENTAS"));
        String ventasToken = login(responsable, b);
        Usuario inactivo = usuario(b, responsable.getRol());
        inactivo.setEstado(false);
        usuarios.save(inactivo);
        String almacen = "/api/almacen";
        enviar(tokenAdmin, post(almacen + "/registrar"), altaAlmacen(null, null, "V7")).andExpect(status().isNoContent());
        enviar(tokenAdmin, post(almacen + "/registrar"), altaAlmacen(b.getId(), responsable.getId(), "V7"))
                .andExpect(status().isNoContent());
        enviar(tokenAdmin, post(almacen + "/registrar"), altaAlmacen(b.getId(), responsable.getId(), "V7"))
                .andExpect(status().isConflict());
        enviar(tokenAdmin, post(almacen + "/registrar"), altaAlmacen(b.getId(), admin.getId(), "OTRO"))
                .andExpect(status().isNotFound());
        enviar(tokenAdmin, post(almacen + "/registrar"), altaAlmacen(b.getId(), inactivo.getId(), "INACTIVO"))
                .andExpect(status().isBadRequest());
        enviar(tokenAdmin, post(almacen + "/registrar"), altaAlmacen(externa.getId(), null, "EXTERNO"))
                .andExpect(status().isNotFound());
        Almacen ajeno = new Almacen();
        ajeno.setSucursal(externa);
        ajeno.setCodigo("EXTERNO");
        ajeno.setEstado(false);
        UUID almacenExterno = almacenes.save(ajeno).getId();
        consultar(tokenAdmin, patch(almacen + "/activar/" + almacenExterno)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Almacén no encontrado con ID: " + almacenExterno));
        UUID almacenB = almacenes.findBySucursalIdAndCodigo(b.getId(), "V7").orElseThrow().getId();
        consultar(tokenAdmin, get(almacen + "/administracion").param("sucursalId", b.getId().toString()).param("estado", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].responsableId").value(responsable.getId().toString()));
        consultar(tokenAdmin, get(almacen + "/buscar/" + almacenB)).andExpect(status().isNotFound());
        consultar(tokenAdmin, get(almacen + "/listarPorSucursal/" + b.getId())).andExpect(status().isNotFound());
        consultar(tokenAdmin, get(almacen + "/listarActivos")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sucursalId").value(a.getId().toString()));
        consultar(ventasToken, get(almacen + "/administracion")).andExpect(status().isForbidden());
        consultar(ventasToken, patch(almacen + "/desactivar/" + almacenB)).andExpect(status().isForbidden());
        consultar(tokenAdmin, get("/api/inventario/stock/almacen/" + almacenB)).andExpect(status().isNotFound());
        consultar(tokenAdmin, patch(almacen + "/desactivar/" + almacenB)).andExpect(status().isNoContent());
        consultar(tokenAdmin, patch(almacen + "/activar/" + almacenB)).andExpect(status().isNoContent());
        enviar(tokenAdmin, patch("/api/usuario/actualizar"),
                new ActualizarUsuarioRequest(responsable.getId(), null, null, a.getId(), null, null))
                .andExpect(status().isNoContent());
        assertThat(almacenes.findById(almacenB).orElseThrow().getResponsable()).isNull();

        String ruta = "/api/serie";
        enviar(tokenAdmin, post(ruta + "/registrar"), new CrearSerieRequest(null, "FACTURA", codigoSerie(), 0L))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.sucursalId").value(a.getId().toString()));
        UUID anterior = UUID.fromString(cuerpo(enviar(tokenAdmin, post(ruta + "/registrar"),
                new CrearSerieRequest(b.getId(), "FACTURA", codigoSerie(), 0L)).andExpect(status().isCreated())).get("id").asText());
        enviar(tokenAdmin, post(ruta + "/sustituir/" + anterior), new CrearSerieRequest(a.getId(), "FACTURA", codigoSerie(), 0L))
                .andExpect(status().isBadRequest());
        enviar(tokenAdmin, post(ruta + "/sustituir/" + anterior), new CrearSerieRequest(null, "VENTA", codigoSerie(), 0L))
                .andExpect(status().isConflict());
        UUID nueva = UUID.fromString(cuerpo(enviar(tokenAdmin, post(ruta + "/sustituir/" + anterior),
                new CrearSerieRequest(null, "FACTURA", codigoSerie(), 0L)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.sucursalId").value(b.getId().toString()))).get("id").asText());
        assertThat(series.findById(anterior).orElseThrow().getEstado()).isFalse();
        consultar(tokenAdmin, get(ruta + "/listarPorSucursal/" + b.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        consultar(tokenAdmin, get(ruta + "/listarActivasPorTipo/" + b.getId()).param("tipoDocumento", "FACTURA"))
                .andExpect(status().isNotFound());
        var principal = authService.validarToken(tokenAdmin);
        var autenticacion = new UsernamePasswordAuthenticationToken(principal, null, principal.autoridades());
        SecurityContextHolder.getContext().setAuthentication(autenticacion);
        try {
            assertThatThrownBy(() -> transacciones.execute(
                    estado -> serieService.generarSiguienteCorrelativo(nueva, "FACTURA", a.getId())))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }
        assertThat(series.findById(nueva).orElseThrow().getUltimoCorrelativo()).isZero();
        consultar(tokenAdmin, patch(ruta + "/desactivar/" + nueva)).andExpect(status().isNoContent());
        consultar(tokenAdmin, patch(ruta + "/activar/" + nueva)).andExpect(status().isNoContent());
    }

    @Test
    void auditoriaUsaLaSucursalHistoricaYNotificacionesManualesSiguenLocales() throws Exception {
        Usuario remoto = usuario(b, rol(false, "NOTIFICACIONES"));
        Usuario ajeno = usuario(externa, rol(false, "NOTIFICACIONES"));
        Usuario limitado = usuario(a, rol(true, "USUARIOS", "NOTIFICACIONES"));
        String tokenLimitado = login(limitado, a);
        login(remoto, b);
        login(ajeno, externa);

        var avisoRemoto = new EmitirNotificacionRequest("Aviso V7", "Prueba", "IN", List.of(remoto.getId()));
        enviar(tokenLimitado, post("/api/notificaciones/emitir"), avisoRemoto).andExpect(status().isForbidden());
        enviar(tokenAdmin, post("/api/notificaciones/emitir"), avisoRemoto).andExpect(status().isBadRequest());
        enviar(tokenAdmin, post("/api/notificaciones/emitir"),
                new EmitirNotificacionRequest("Aviso V7", "Prueba", "IN", List.of(limitado.getId())))
                .andExpect(status().isNoContent());
        consultar(tokenLimitado, get("/api/notificaciones/misNotificaciones")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        enviar(tokenAdmin, patch("/api/usuario/actualizar"),
                new ActualizarUsuarioRequest(remoto.getId(), null, null, a.getId(), null, null))
                .andExpect(status().isNoContent());
        String auditoria = "/api/auditoria/listar";
        consultar(tokenLimitado, get(auditoria).param("usuarioId", remoto.getId().toString()).param("accion", "LOGIN").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].usuarioId").value(remoto.getId().toString()));
        consultar(tokenLimitado, get(auditoria).param("usuarioId", ajeno.getId().toString()).param("accion", "LOGIN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        enviar(null, post("/api/auth/login"), new InicioSesionRequest(correo(), CLAVE)).andExpect(status().isUnauthorized());
        consultar(tokenLimitado, get(auditoria).param("accion", "LOGIN_FALLIDO"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        enviar(null, post("/api/auth/login"), new InicioSesionRequest(limitado.getCorreo(), "Contraseña incorrecta"))
                .andExpect(status().isUnauthorized());
        consultar(tokenLimitado, get(auditoria).param("accion", "LOGIN_FALLIDO"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void rolCompletoCompartidoSePuedeRenombrarPeroNoEliminarTodosSusAdministradores() throws Exception {
        Usuario remoto = usuario(b, admin.getRol());
        String tokenRemoto = login(remoto, b);
        Set<UUID> catalogo = privilegios.obtenerCatalogo();
        String ruta = "/api/rol/actualizar";
        enviar(tokenAdmin, patch(ruta), new ActualizarRolRequest(admin.getRol().getId(), "Coordinacion " + empresa.getRuc(), catalogo))
                .andExpect(status().isOk());
        enviar(tokenAdmin, patch(ruta), new ActualizarRolRequest(admin.getRol().getId(), admin.getRol().getNombre(), ids("USUARIOS")))
                .andExpect(status().isBadRequest());
        Rol reemplazo = rol(false);
        enviar(tokenAdmin, patch("/api/usuario/actualizar"),
                new ActualizarUsuarioRequest(admin.getId(), null, null, null, null, reemplazo.getId()))
                .andExpect(status().isNoContent());
        consultar(tokenAdmin, patch("/api/usuario/desactivar/" + remoto.getId())).andExpect(status().isNoContent());
        consultar(tokenRemoto, get("/api/auth/me")).andExpect(status().isUnauthorized());
        consultar(tokenAdmin, patch("/api/usuario/desactivar/" + admin.getId())).andExpect(status().isBadRequest());
        assertThat(usuarios.findRolesActivosDeEmpresa(empresa.getId())).extracting(Rol::getId).containsExactly(reemplazo.getId());
    }

    @Test
    void desactivacionYDegradacionConcurrentesConservanUnAdministradorEfectivo() throws Exception {
        Usuario remoto = usuario(b, rol(false));
        String tokenRemoto = login(remoto, b);
        CountDownLatch listos = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var desactivar = hilos.submit(() -> {
                listos.countDown();
                assertThat(iniciar.await(10, TimeUnit.SECONDS)).isTrue();
                return consultar(tokenAdmin, patch("/api/usuario/desactivar/" + admin.getId()))
                        .andReturn().getResponse().getStatus();
            });
            var degradar = hilos.submit(() -> {
                listos.countDown();
                assertThat(iniciar.await(10, TimeUnit.SECONDS)).isTrue();
                return enviar(tokenRemoto, patch("/api/rol/actualizar"),
                        new ActualizarRolRequest(remoto.getRol().getId(), remoto.getRol().getNombre(), ids("USUARIOS")))
                        .andReturn().getResponse().getStatus();
            });
            assertThat(listos.await(10, TimeUnit.SECONDS)).isTrue();
            iniciar.countDown();
            assertThat(List.of(desactivar.get(20, TimeUnit.SECONDS), degradar.get(20, TimeUnit.SECONDS)))
                    .isIn(List.of(204, 400), List.of(400, 200));
        }

        Set<UUID> catalogo = privilegios.obtenerCatalogo();
        assertThat(usuarios.findRolesActivosDeEmpresa(empresa.getId()))
                .filteredOn(rol -> privilegios.tieneTodosLosModulos(rol.getModulos(), catalogo)).hasSize(1);
    }

    private Empresa empresaDePrueba() {
        Empresa entidad = new Empresa();
        entidad.setRuc("2099%07d".formatted(NUMERO_EMPRESA.incrementAndGet()));
        entidad.setRazonSocial("Empresa V7 " + entidad.getRuc());
        entidad.setCreacion(LocalDateTime.now());
        return empresas.save(entidad);
    }

    private Sucursal sucursal(Empresa propietaria, String codigo, boolean activa) {
        Sucursal sucursal = new Sucursal();
        sucursal.setEmpresa(propietaria);
        sucursal.setCodigoEstablecimiento(codigo);
        sucursal.setNombre("Sucursal " + codigo);
        sucursal.setEstado(activa);
        return sucursales.save(sucursal);
    }

    private Rol rol(boolean flagLegado, String... codigos) {
        Rol rol = new Rol();
        rol.setNombre("ROL V7 " + UUID.randomUUID());
        rol.setEsAdministrador(flagLegado);
        Set<String> elegibles = Set.of(codigos);
        rol.setModulos(modulos.findAll().stream().filter(modulo -> elegibles.isEmpty() || elegibles.contains(modulo.getCodigo()))
                .collect(Collectors.toCollection(HashSet::new)));
        return roles.save(rol);
    }

    private Set<UUID> ids(String... codigos) {
        return Arrays.stream(codigos).map(codigo -> modulos.findByCodigo(codigo).orElseThrow())
                .map(Modulo::getId).collect(Collectors.toSet());
    }

    private Usuario usuario(Sucursal sucursal, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setNombre("Usuario");
        usuario.setApellido("Multisucursal");
        usuario.setSucursal(sucursal);
        usuario.setRol(rol);
        usuario.setCorreo(correo());
        usuario.setPasswordHash(hash);
        return usuarios.save(usuario);
    }

    private String login(Usuario usuario, Sucursal sucursal) throws Exception {
        return cuerpo(enviar(null, post("/api/auth/login"), new InicioSesionRequest(usuario.getCorreo(), CLAVE))
                .andExpect(status().isOk()).andExpect(jsonPath("$.usuario.sucursalId").value(sucursal.getId().toString())))
                .get("tokenAcceso").asText();
    }

    private String correo() {
        return UUID.randomUUID() + "@test.com";
    }

    private CrearAlmacenRequest altaAlmacen(UUID sucursal, UUID responsable, String codigo) {
        return new CrearAlmacenRequest(sucursal, responsable, codigo, null, null, null, null, null);
    }

    private String codigoSerie() {
        return "V7" + UUID.randomUUID().toString().substring(0, 8);
    }

    private ResultActions consultar(String token, MockHttpServletRequestBuilder solicitud) throws Exception {
        if (token != null) {
            solicitud.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(solicitud);
    }

    private ResultActions enviar(String token, MockHttpServletRequestBuilder solicitud, Object datos) throws Exception {
        return consultar(token, solicitud.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(datos)));
    }

    private JsonNode cuerpo(ResultActions resultado) throws Exception {
        return json.readTree(resultado.andReturn().getResponse().getContentAsString());
    }
}
