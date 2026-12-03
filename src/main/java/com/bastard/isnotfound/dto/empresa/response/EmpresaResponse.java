package com.bastard.isnotfound.dto.empresa.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record EmpresaResponse(
        UUID id,
        String ruc,
        String razonSocial,
        String nombreComercial,
        String direccionFiscal,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        String telefono,
        String email,
        String logo,
        LocalDateTime creacion,
        LocalDateTime modificacion
) {}
