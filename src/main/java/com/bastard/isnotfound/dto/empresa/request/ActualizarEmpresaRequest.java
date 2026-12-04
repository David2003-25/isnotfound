package com.bastard.isnotfound.dto.empresa.request;

import jakarta.validation.constraints.Email;

public record ActualizarEmpresaRequest(
        String ruc,
        String razonSocial,
        String nombreComercial,
        String direccionFiscal,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        String telefono,
        @Email String email
) {}
