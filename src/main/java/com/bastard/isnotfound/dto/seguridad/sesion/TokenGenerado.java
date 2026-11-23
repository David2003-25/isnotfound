package com.bastard.isnotfound.dto.seguridad.sesion;

import java.time.Instant;

public record TokenGenerado(
    String tokenAcceso,
    String jti,
    Instant fechaExpiracion
) {}
