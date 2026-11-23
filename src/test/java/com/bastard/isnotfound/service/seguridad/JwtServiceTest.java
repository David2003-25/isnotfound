package com.bastard.isnotfound.service.seguridad;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.bastard.isnotfound.dto.seguridad.sesion.TokenGenerado;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;

public class JwtServiceTest {
@Test
    void debeGenerarYValidarToken() {
        String secreto ="MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
        JwtService jwtService = new JwtService(secreto, 3600000, "erp-backend");
        UUID idUsuario = UUID.randomUUID();
        TokenGenerado token =jwtService.generarToken(idUsuario);

        Claims claims = jwtService.obtenerPayloadToken(token.tokenAcceso());

        assertEquals(idUsuario.toString(),claims.getSubject());

        assertEquals(token.jti(),claims.getId());

        assertEquals("erp-backend",claims.getIssuer());
    }

@Test
    void debeRechazarTokenManipulado() {
        String secreto ="MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

        JwtService jwtService = new JwtService(secreto,3600000,"erp-backend");

        UUID idUsuario = UUID.randomUUID();

        TokenGenerado token =jwtService.generarToken(idUsuario);

        String jwtOriginal = token.tokenAcceso();

        String[] partes = jwtOriginal.split("\\.");

        char primerCaracter = partes[2].charAt(0);

        partes[2] = (primerCaracter == 'A' ? "B" : "A")
            + partes[2].substring(1);

        String jwtManipulado = String.join(".", partes);

        assertThrows(io.jsonwebtoken.security.SignatureException.class,() -> jwtService.obtenerPayloadToken(jwtManipulado)
        );
    }
    @Test
    void debeRechazarTokenExpirado() throws InterruptedException {

        String secreto = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

        JwtService jwtService = new JwtService(secreto,1000,"erp-backend");

        UUID idUsuario = UUID.randomUUID();

        TokenGenerado token = jwtService.generarToken(idUsuario);

        Thread.sleep(2200);

        assertThrows(
            ExpiredJwtException.class,
            () -> jwtService.obtenerPayloadToken(
                token.tokenAcceso()
            )
        );
    }
}
