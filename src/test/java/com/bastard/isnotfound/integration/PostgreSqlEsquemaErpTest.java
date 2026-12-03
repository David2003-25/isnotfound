package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.repository.seguridad.RolRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PostgreSqlEsquemaErpTest extends PostgresTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ModuloRepository moduloRepository;

    @Autowired
    private RolRepository rolRepository;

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

        assertThat(empresaRepository.count()).isGreaterThanOrEqualTo(1);
        assertThat(moduloRepository.count()).isEqualTo(7);
        assertThat(rolRepository.findFirstByEsAdministradorTrue()).isPresent();
        assertThat(serieRepository.count()).isGreaterThanOrEqualTo(10);
    }
}
