package com.bastard.isnotfound.service.seguridad;

import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.stereotype.Service;

import com.bastard.isnotfound.dto.seguridad.sesion.TokenGenerado;

import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;

@Service 
public class JwtService {

    private final SecretKey clave;
    private final long expiracion;
    private final String emisor;

    public JwtService(
        @Value  ("${jwt.secret}") String secreto,
        @Value ("${jwt.expiration}") long expiracion,
        @Value ("${jwt.issuer}") String emisor
        )
    {
        byte[] bytes = Decoders.BASE64.decode(secreto);
        if (expiracion <= 0) {
            throw new IllegalArgumentException("La expiración del JWT debe ser positiva");
        }
        this.clave = Keys.hmacShaKeyFor(bytes);
        this.expiracion = expiracion;
        this.emisor = emisor;
    }
    
    public TokenGenerado generarToken(UUID idUsuario){
        Instant ahora = Instant.now();
        Instant expiracionToken = ahora.plusMillis(expiracion);

        String jti = UUID.randomUUID().toString();

        String jwt = Jwts.builder()
                    .subject(idUsuario.toString())
                    .issuer(emisor)
                    .issuedAt(Date.from(ahora))
                    .expiration(Date.from(expiracionToken))
                    .id(jti)
                    .signWith(clave)
                    .compact();
        return new TokenGenerado(
            jwt,
            jti,
            expiracionToken
        );
    }

    /*
    Errores que puede llegar a tener:
    si el mensaje fue tocado : SignatureException
    si expiro : ExpiredJwtException
    si el emisor no es el mismo : IncorrectClaimException
    */
    public Claims obtenerPayloadToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(clave)
                .requireIssuer(emisor)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        if (claims.getSubject() == null ||
            claims.getId() == null ||
            claims.getExpiration() == null) {
            throw new JwtException("El JWT no contiene los claims obligatorios");
        }

        return claims;
    }
}
