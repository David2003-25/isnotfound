package com.bastard.isnotfound.dto.ventas.response;

import com.bastard.isnotfound.model.enums.Moneda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ProformaResponse(
        UUID id,
        UUID clienteId,
        String clienteRazonSocial,
        UUID usuarioId,
        String usuarioNombre,
        UUID serieId,
        String serie,
        Long correlativo,
        String numeroCompleto,
        Moneda moneda,
        LocalDate fechaProforma,
        LocalDate fechaVencimiento,
        String estado,
        String observaciones,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal igv,
        BigDecimal otrosCargos,
        BigDecimal importeTotal,
        List<DetalleProformaResponse> detalles
) {}
