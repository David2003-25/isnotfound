package com.bastard.isnotfound.dto.catalogo.response;

public record UnidadMedidaResponse(
        Integer id,
        String nombre,
        String codigo,
        Boolean estado
) {}
