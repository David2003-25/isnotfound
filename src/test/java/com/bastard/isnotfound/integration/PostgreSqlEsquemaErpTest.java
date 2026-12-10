package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.service.seguridad.PoliticaPrivilegiosService;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PostgreSqlEsquemaErpTest extends PostgresTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ModuloRepository moduloRepository;

    @Autowired
    private PoliticaPrivilegiosService privilegios;

    @Autowired
    private SerieRepository serieRepository;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Test
    void debeAplicarFlywayValidarHibernateYVerificarIndicesParcialesPostgres() {
        Integer flywaySuccess = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM dbo.flyway_schema_history WHERE success = true",
                Integer.class);
        assertThat(flywaySuccess).isNotNull().isGreaterThanOrEqualTo(4);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT success FROM dbo.flyway_schema_history WHERE version = '6'", Boolean.class)).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT success FROM dbo.flyway_schema_history WHERE version = '7'", Boolean.class)).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT success FROM dbo.flyway_schema_history WHERE version = '8'", Boolean.class)).isTrue();
        assertThat(jdbcTemplate.queryForList("""
                SELECT indexname FROM pg_indexes WHERE schemaname = 'dbo' AND tablename = 'almacenes'
                """, String.class)).contains("uq_almacenes_sucursal_codigo").doesNotContain("almacenes_codigo_key");

        List<String> tablas = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'dbo'",
                String.class);
        assertThat(tablas).contains(
                "empresa", "sucursales", "series", "modulos", "roles", "roles_modulos",
                "usuarios", "sesiones", "auditorias_eventos", "categorias", "unidades_medidas",
                "productos", "productos_presentaciones", "proveedores", "productos_proveedor",
                "almacenes", "productos_sucursales", "productos_almacenes", "movimientos_inventario", "pedidos",
                "detalles_pedido", "compras", "detalles_compra", "clientes", "proformas",
                "detalles_proforma", "ventas", "detalles_ventas", "traslados", "detalles_traslado",
                "guias_remision", "detalles_guia_remision", "devoluciones", "detalles_devolucion",
                "comprobantes", "detalles_comprobante", "notificaciones", "notificaciones_usuarios"
        );

        List<String> indicesParciales = jdbcTemplate.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = 'dbo' AND indexdef LIKE '%WHERE%'",
                String.class);
        assertThat(indicesParciales).contains(
                "uq_compras_pedido_id",
                "uq_ventas_proforma_id",
                "uq_comprobantes_venta_id",
                "uq_gre_traslado_id",
                "uq_series_activa_sucursal_tipo"
        );

        List<String> columnas = jdbcTemplate.queryForList("""
                SELECT table_name || '.' || column_name
                FROM information_schema.columns
                WHERE table_schema = 'dbo'
                """, String.class);
        assertThat(columnas).doesNotContain(
                "pedidos.tasa_impuesto", "pedidos.igv", "pedidos.otros_cargos",
                "compras.tasa_impuesto", "compras.igv", "compras.otros_cargos",
                "proformas.otros_cargos", "ventas.otros_cargos", "comprobantes.otros_cargos");
        assertThat(columnas).contains(
                "pedidos.importe_total", "compras.importe_total", "compras.pedido_id",
                "detalles_pedido.total", "detalles_compra.total", "productos.tipo_afectacion_igv",
                "proformas.igv", "ventas.igv", "comprobantes.igv", "comprobantes.motivo",
                "detalles_proforma.igv", "detalles_proforma.tipo_afeccion", "detalles_proforma.codigo_producto",
                "detalles_ventas.igv", "detalles_ventas.tipo_afeccion",
                "detalles_comprobante.igv", "detalles_comprobante.tipo_afeccion");
        assertThat(jdbcTemplate.queryForList("""
                SELECT constraint_name FROM information_schema.table_constraints
                WHERE table_schema = 'dbo'
                """, String.class)).contains("ck_productos_afectacion_igv", "ck_comprobantes_origen_exclusivo",
                        "uq_pedidos_serie_correlativo", "uq_compras_serie_correlativo");

        assertThat(empresaRepository.count()).isGreaterThanOrEqualTo(1);
        assertThat(moduloRepository.count()).isEqualTo(7);
        assertThat(privilegios.existeAdministradorEfectivo(
                empresaRepository.findAll().getFirst().getId(), privilegios.obtenerCatalogo())).isTrue();
        assertThat(serieRepository.count()).isGreaterThanOrEqualTo(10);
    }

    @Test
    void debeProtegerDatosHistoricosYPermitirMigrarDocumentosCompatiblesDesdeV5() {
        // V1 crea explícitamente dbo. La preparación se hace en otra base del mismo contenedor.
        String base = "isnotfound_migracion_v5";
        jdbcTemplate.execute("CREATE DATABASE " + base);
        var origen = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl().replace("/" + POSTGRES.getDatabaseName(), "/" + base),
                POSTGRES.getUsername(), POSTGRES.getPassword());
        var datos = new JdbcTemplate(origen);

        Flyway.configure().dataSource(origen).defaultSchema("dbo").target("5").load().migrate();
        datos.execute("""
                INSERT INTO dbo.empresa (id, ruc, razon_social, creacion)
                VALUES (gen_random_uuid(), '20000000001', 'Empresa de prueba', now());
                INSERT INTO dbo.sucursales (id, empresa_id, codigo_establecimiento, nombre)
                SELECT gen_random_uuid(), id, '0000', 'Principal' FROM dbo.empresa;
                INSERT INTO dbo.series (id, sucursal_id, tipo_documento, serie)
                SELECT gen_random_uuid(), s.id, t.tipo, t.serie
                FROM dbo.sucursales s CROSS JOIN (VALUES ('PEDIDO', 'P001'), ('VENTA', 'V001'),
                        ('FACTURA', 'F001'), ('NOTA_DEBITO', 'ND01')) t(tipo, serie);
                INSERT INTO dbo.roles (id, name) VALUES (gen_random_uuid(), 'Prueba');
                INSERT INTO dbo.usuarios (id, sucursal_id, nombre, apellido, correo, password_hash, rol_id)
                SELECT gen_random_uuid(), s.id, 'Usuario', 'Prueba', 'prueba@example.test', 'fixture', r.id
                FROM dbo.sucursales s CROSS JOIN dbo.roles r;
                INSERT INTO dbo.proveedores (id, razon_social) VALUES (gen_random_uuid(), 'Proveedor de prueba');
                INSERT INTO dbo.clientes (id, ruc, razon_social)
                VALUES (gen_random_uuid(), '20000000002', 'Cliente de prueba');
                INSERT INTO dbo.pedidos (id, usuario_id, proveedor_id, serie_id, correlativo, fecha_registro,
                        moneda, tasa_impuesto, subtotal, descuentos, importe_total, estado)
                SELECT gen_random_uuid(), u.id, p.id, s.id, 1, now(), 'PEN', 0.18, 500, 25, 475, 'REGISTRADO'
                FROM dbo.usuarios u CROSS JOIN dbo.proveedores p CROSS JOIN dbo.series s
                WHERE s.tipo_documento = 'PEDIDO';
                INSERT INTO dbo.ventas (id, serie_id, correlativo, cliente_id, usuario_id, fecha_venta, moneda, forma_pago)
                SELECT gen_random_uuid(), s.id, 1, c.id, u.id, now(), 'PEN', 'CONTADO'
                FROM dbo.series s CROSS JOIN dbo.clientes c CROSS JOIN dbo.usuarios u
                WHERE s.tipo_documento = 'VENTA';
                INSERT INTO dbo.comprobantes (id, serie_id, correlativo, venta_id, usuario_id, fecha_emision,
                        moneda, emisor_ruc, emisor_razon_social, receptor_ruc, receptor_razon_social)
                SELECT gen_random_uuid(), s.id, 1, v.id, v.usuario_id, now(), v.moneda,
                        '20000000001', 'Empresa', '20000000002', 'Cliente'
                FROM dbo.ventas v CROSS JOIN dbo.series s WHERE s.tipo_documento = 'FACTURA';
                INSERT INTO dbo.comprobantes (id, serie_id, correlativo, comprobante_referencia_id, usuario_id,
                        fecha_emision, moneda, motivo, emisor_ruc, emisor_razon_social, receptor_ruc, receptor_razon_social)
                SELECT gen_random_uuid(), s.id, 1, f.id, f.usuario_id, now(), f.moneda, 'CARGOS_ADICIONALES',
                        f.emisor_ruc, f.emisor_razon_social, f.receptor_ruc, f.receptor_razon_social
                FROM dbo.comprobantes f CROSS JOIN dbo.series s WHERE s.tipo_documento = 'NOTA_DEBITO';
                """);

        Flyway flyway = Flyway.configure().dataSource(origen).defaultSchema("dbo").target("6").load();
        assertThatThrownBy(flyway::migrate).isInstanceOf(FlywayException.class).hasMessageContaining("V6: dbo.pedidos");
        assertThat(datos.queryForObject("SELECT tasa_impuesto FROM dbo.pedidos", BigDecimal.class))
                .isEqualByComparingTo("0.18");

        // Los cambios siguientes modifican únicamente la fixture y permiten probar el siguiente guard.
        datos.update("UPDATE dbo.pedidos SET tasa_impuesto = 0");
        assertThatThrownBy(flyway::migrate).isInstanceOf(FlywayException.class)
                .hasMessageContaining("V6: dbo.comprobantes");
        assertThat(datos.queryForObject("""
                SELECT motivo FROM dbo.comprobantes WHERE comprobante_referencia_id IS NOT NULL
                """, String.class)).isEqualTo("CARGOS_ADICIONALES");
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("5");
        assertThat(datos.queryForObject("SELECT otros_cargos FROM dbo.ventas", BigDecimal.class))
                .isEqualByComparingTo("0");

        datos.update("UPDATE dbo.comprobantes SET motivo = 'CORRECCION_PRECIO' WHERE motivo = 'CARGOS_ADICIONALES'");
        assertThat(flyway.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(datos.queryForObject("SELECT importe_total FROM dbo.pedidos", BigDecimal.class))
                .isEqualByComparingTo("475");
        assertThat(datos.queryForObject("""
                SELECT motivo FROM dbo.comprobantes WHERE comprobante_referencia_id IS NOT NULL
                """, String.class)).isEqualTo("CORRECCION_PRECIO");

        datos.update("""
                INSERT INTO dbo.almacenes (id, sucursal_id, codigo)
                SELECT gen_random_uuid(), id, 'PREVIO' FROM dbo.sucursales
                """);
        assertThat(Flyway.configure().dataSource(origen).defaultSchema("dbo").target("7").load().migrate().migrationsExecuted)
                .isEqualTo(1);
        assertThat(datos.queryForObject("SELECT codigo FROM dbo.almacenes", String.class)).isEqualTo("PREVIO");

        datos.execute("""
                INSERT INTO dbo.categorias (nombre) VALUES ('Histórico');
                INSERT INTO dbo.unidades_medidas (nombre, codigo) VALUES ('Unidad', 'UNI');
                INSERT INTO dbo.productos (id, categoria_id, unidad_medida_id, nombre, codigo_producto, tipo_afectacion_igv)
                SELECT gen_random_uuid(), c.id, u.id, 'Producto previo', 'PREVIO', 'GRAVADO'
                FROM dbo.categorias c CROSS JOIN dbo.unidades_medidas u;
                INSERT INTO dbo.series (id, sucursal_id, tipo_documento, serie)
                SELECT gen_random_uuid(), s.id, 'PROFORMA', 'PF01' FROM dbo.sucursales s;
                INSERT INTO dbo.proformas (id, cliente_id, usuario_id, serie_id, correlativo, fecha_proforma, moneda, estado)
                SELECT gen_random_uuid(), c.id, u.id, s.id, 1, current_date, 'PEN', 'VIGENTE'
                FROM dbo.clientes c CROSS JOIN dbo.usuarios u CROSS JOIN dbo.series s
                WHERE s.tipo_documento = 'PROFORMA';
                INSERT INTO dbo.detalles_proforma (id, proforma_id, producto_id, cantidad, precio_unitario, total)
                SELECT gen_random_uuid(), p.id, pr.id, 1, 10, 10 FROM dbo.proformas p CROSS JOIN dbo.productos pr;
                """);
        assertThat(Flyway.configure().dataSource(origen).defaultSchema("dbo").load().migrate().migrationsExecuted)
                .isEqualTo(1);
        datos.update("UPDATE dbo.productos SET codigo_producto = 'NUEVO'");
        assertThat(datos.queryForObject("SELECT codigo_producto FROM dbo.detalles_proforma", String.class)).isEqualTo("PREVIO");
    }
}
