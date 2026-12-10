package com.bastard.isnotfound.integration;

import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.seguridad.ModuloRepository;
import com.bastard.isnotfound.repository.seguridad.RolRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import com.bastard.isnotfound.service.seguridad.PoliticaPrivilegiosService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:isnotfound_bootstrap_v7;MODE=PostgreSQL;INIT=CREATE SCHEMA IF NOT EXISTS dbo")
@ActiveProfiles("test-h2")
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class BootstrapPrivilegiosErpTest {
    @Autowired @Qualifier("crearDatosIniciales") private CommandLineRunner bootstrap;
    @Autowired private RolRepository roles;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private ModuloRepository modulos;
    @Autowired private PoliticaPrivilegiosService privilegios;
    @Autowired private EntityManager em;

    @Test
    void reiniciarConRolCompletoRenombradoNoRecreaRolNiRestableceContrasena() throws Exception {
        Usuario inicial = usuarios.findAll().getFirst();
        String hash = inicial.getPasswordHash();
        Rol rol = inicial.getRol();
        rol.setNombre("Coordinacion de la empresa");
        assertThat(rol.getEsAdministrador()).isFalse();

        bootstrap.run();

        em.flush();
        em.clear();
        Usuario despues = usuarios.findById(inicial.getId()).orElseThrow();
        assertThat(despues.getPasswordHash()).isEqualTo(hash);
        assertThat(despues.getRol().getNombre()).isEqualTo("Coordinacion de la empresa");
        assertThat(roles.findByNombre("ADMINISTRADOR")).isEmpty();
        assertThat(usuarios.count()).isEqualTo(1);
        assertThat(privilegios.esAdministradorEfectivo(despues, privilegios.obtenerCatalogo())).isTrue();
    }

    @Test
    void catalogoVacioONuevoModuloNoOtorganPrivilegiosYReinicioAdvierte(CapturedOutput salida) throws Exception {
        Usuario inicial = usuarios.findAll().getFirst();
        assertThat(privilegios.esAdministradorEfectivo(inicial, Set.of())).isFalse();
        Modulo nuevo = new Modulo();
        nuevo.setCodigo("PRUEBA_BOOTSTRAP");
        nuevo.setNombre("Modulo de prueba");
        modulos.save(nuevo);
        assertThat(privilegios.esAdministradorEfectivo(inicial, privilegios.obtenerCatalogo())).isFalse();

        bootstrap.run();

        em.flush();
        em.clear();
        Usuario despues = usuarios.findById(inicial.getId()).orElseThrow();
        assertThat(despues.getRol().getModulos()).extracting(Modulo::getCodigo).doesNotContain("PRUEBA_BOOTSTRAP");
        assertThat(usuarios.count()).isEqualTo(1);
        assertThat(salida).contains("La empresa carece de un administrador efectivo");
    }

    @Test
    void sinUsuariosCreaCuentaCompletaAunqueElNombreDelRolYaEsteOcupado() throws Exception {
        Usuario inicial = usuarios.findAll().getFirst();
        Rol incompleto = inicial.getRol();
        incompleto.setModulos(new HashSet<>(Set.of(modulos.findByCodigo("VENTAS").orElseThrow())));
        usuarios.delete(inicial);
        em.flush();

        bootstrap.run();

        em.flush();
        em.clear();
        Usuario creado = usuarios.findAll().getFirst();
        assertThat(creado.getRol().getId()).isNotEqualTo(incompleto.getId());
        assertThat(privilegios.esAdministradorEfectivo(creado, privilegios.obtenerCatalogo())).isTrue();
        assertThat(roles.findByNombre("ADMINISTRADOR").orElseThrow().getModulos())
                .extracting(Modulo::getCodigo).containsExactly("VENTAS");
    }
}
