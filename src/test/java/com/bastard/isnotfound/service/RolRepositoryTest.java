package com.bastard.isnotfound.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.repository.seguridad.RolRepository;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test-h2")
@Transactional
class RolRepositoryTest {

    @Autowired
    private RolRepository rolRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void debeGuardarYRecuperarModulosDeUnRol() {

        // 1. Creamos el módulo
        Modulo modulo = new Modulo();
        modulo.setNombre("Modulo Prueba");
        modulo.setCodigo("MOD_TEST");

        entityManager.persist(modulo);

        // 2. Creamos el rol y asociamos el módulo
        Rol rol = new Rol();
        rol.setNombre("ROL_TEST_REPO");
        rol.getModulos().add(modulo);

        Rol rolGuardado = rolRepository.save(rol);

        // 3. Sincronizamos los cambios con H2
        entityManager.flush();

        // 4. Limpiamos el contexto de persistencia
        entityManager.clear();

        // 5. Recuperamos el rol desde la base de datos
        Rol rolRecuperado = rolRepository.findById(
            rolGuardado.getId()
        ).orElseThrow();

        // 6. Verificamos los módulos recuperados
        assertEquals(1, rolRecuperado.getModulos().size());

        assertEquals(
            "MOD_TEST",
            rolRecuperado.getModulos()
                .iterator()
                .next()
                .getCodigo()
        );
    }
}

