package com.bastard.isnotfound.dto.catalogo.response;

public record CategoriaResponse(
        Integer id,
        String nombre,
        String descripcion,
        Boolean estado
) {}
