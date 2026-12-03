
package com.bastard.isnotfound.service.seguridad;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.seguridad.Modulo;
import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import org.springframework.test.context.transaction.TestTransaction;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import jakarta.persistence.EntityManager;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test-h2")
@Transactional
class AuthServiceIntegracionTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void debeRecuperarAutoridadesDesdeH2() {

        // 1. Datos auxiliares para la sucursal
        UUID empresaId = UUID.randomUUID();
        UUID sucursalId = UUID.randomUUID();

        entityManager.createNativeQuery("""
                INSERT INTO dbo.empresa
                    (id, creacion, ruc, razon_social)
                VALUES
                    (:id, CURRENT_TIMESTAMP, :ruc, :razon)
                """)
                .setParameter("id", empresaId)
                .setParameter("ruc", "20999999991")
                .setParameter("razon", "Empresa de prueba")
                .executeUpdate();

        entityManager.createNativeQuery("""
                INSERT INTO dbo.sucursales
                    (id, empresa_id, codigo_establecimiento,
                     nombre, estado)
                VALUES
                    (:id, :empresaId, :codigo, :nombre, true)
                """)
                .setParameter("id", sucursalId)
                .setParameter("empresaId", empresaId)
                .setParameter("codigo", "0001")
                .setParameter("nombre", "Sucursal de prueba")
                .executeUpdate();

        // 2. Guardamos un módulo
        Modulo modulo = new Modulo();
        modulo.setNombre("Usuarios");
        modulo.setCodigo("USUARIOS");

        entityManager.persist(modulo);

        // 3. Guardamos un rol con ese módulo
        Rol rol = new Rol();
        rol.setNombre("ROL_AUTH_TEST");
        rol.getModulos().add(modulo);

        entityManager.persist(rol);

        // 4. Guardamos un usuario
        Usuario usuario = new Usuario();
        usuario.setNombre("Carlos");
        usuario.setApellido("Prueba");
        usuario.setCorreo("carlos.prueba@ejemplo.com");
        usuario.setPasswordHash("hash-de-prueba");
        usuario.setEstado(true);
        usuario.setRol(rol);

        Sucursal sucursal = entityManager.getReference(
                Sucursal.class, sucursalId);
        usuario.setSucursal(sucursal);

        entityManager.persist(usuario);

        // 5. Creamos una sesión válida
        String jti = UUID.randomUUID().toString();

        Sesion sesion = new Sesion();
        sesion.setUsuario(usuario);
        sesion.setJti(jti);
        sesion.setRevocado(false);
        sesion.setFechaInicio(java.time.Instant.now());
        sesion.setFechaVencimiento(
                java.time.Instant.now().plusSeconds(3600));

        entityManager.persist(sesion);

        // 6. Forzamos la persistencia y limpiamos
        entityManager.flush();
        entityManager.clear();

        TestTransaction.flagForCommit();
        TestTransaction.end();

        // 7. Simulamos un JWT ya validado
        Claims claims = Jwts.claims()
                .subject(usuario.getId().toString())
                .id(jti)
                .build();

        when(jwtService.obtenerPayloadToken("token-valido"))
                .thenReturn(claims);

        // 8. Ejecutamos el AuthService real
        SesionAutenticada resultado = authService.validarToken("token-valido");

        // 9. Comprobamos la identidad y autoridad
        assertEquals(usuario.getId(), resultado.idUsuario());
        assertEquals(jti, resultado.jti());

        assertTrue(
                resultado.autoridades().stream()
                        .anyMatch(autoridad -> autoridad.getAuthority().equals("USUARIOS")));
    }
}
