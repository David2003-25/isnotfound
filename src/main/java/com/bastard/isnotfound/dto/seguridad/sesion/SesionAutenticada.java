package com.bastard.isnotfound.dto.seguridad.sesion;

import java.util.Collection;
import java.util.UUID;

import org.springframework.security.core.GrantedAuthority;

public record SesionAutenticada(
    UUID idUsuario,
    String jti,
    Collection<? extends GrantedAuthority> autoridades
) {}
