package com.bastard.isnotfound.dto.seguridad.response;

import java.time.Instant;

public record LoginResponse(
    String tokenAcceso,
    String tipoToken,
    Instant fechaExpiracion,
    UsuarioTokenResponse usuario
) {}
