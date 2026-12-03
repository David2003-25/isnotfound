package com.bastard.isnotfound.service.seguridad;

import com.bastard.isnotfound.dto.seguridad.sesion.TokenGenerado;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private final SecretKey clave;
    private final long expiracion;
    private final String emisor;
    private final Clock clock;

    public JwtService(String secreto, long expiracion, String emisor) {
        this(secreto, expiracion, emisor, Clock.systemUTC());
    }

    @Autowired
    public JwtService(
            @Value("${jwt.secret}") String secreto,
            @Value("${jwt.expiration:3600000}") long expiracion,
            @Value("${jwt.issuer}") String emisor,
            @Autowired(required = false) Clock clock) {
        byte[] bytes = Decoders.BASE64.decode(secreto);
        if (expiracion <= 0) {
            throw new IllegalArgumentException("La expiración del JWT debe ser positiva");
        }
        this.clave = Keys.hmacShaKeyFor(bytes);
        this.expiracion = expiracion;
        this.emisor = emisor;
        this.clock = clock != null ? clock : Clock.systemUTC();
    }

    public TokenGenerado generarToken(UUID idUsuario) {
        Instant ahora = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiracionToken = ahora.plusMillis(expiracion).truncatedTo(ChronoUnit.SECONDS);
        if (!expiracionToken.isAfter(ahora)) {
            expiracionToken = ahora.plusSeconds(1);
        }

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

    public Claims obtenerPayloadToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(clave)
                .requireIssuer(emisor)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();

        if (claims.getSubject() == null
                || claims.getId() == null
                || claims.getExpiration() == null) {
            throw new JwtException("El JWT no contiene los claims obligatorios");
        }

        return claims;
    }
}
