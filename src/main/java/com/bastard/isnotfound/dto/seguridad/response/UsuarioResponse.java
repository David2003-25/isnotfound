package com.bastard.isnotfound.dto.seguridad.response;

public record UsuarioResponse(
    String sucursal,
    String nombre,
    String apellido,
    String correo,
    String rol
) {}
