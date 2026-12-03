package com.bastard.isnotfound.dto.ventas.response;

import com.bastard.isnotfound.model.enums.EstadoDespacho;
import com.bastard.isnotfound.model.enums.FormaPago;
import com.bastard.isnotfound.model.enums.Moneda;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record VentaResponse(
        UUID id,
        UUID serieId,
        String serie,
        Long correlativo,
        String numeroCompleto,
        UUID clienteId,
        String clienteRazonSocial,
        UUID proformaId,
        UUID usuarioId,
        String usuarioNombre,
        LocalDateTime fechaVenta,
        Moneda moneda,
        FormaPago formaPago,
        EstadoDespacho estado,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal igv,
        BigDecimal otrosCargos,
        BigDecimal importeTotalOriginal,
        BigDecimal importeVigente,
        List<DetalleVentaResponse> detalles,
        DocumentoResumenResponse factura,
        List<DocumentoResumenResponse> guiasRemision,
        List<DocumentoResumenResponse> notasCredito,
        List<DocumentoResumenResponse> notasDebito,
        List<DocumentoResumenResponse> devoluciones
) {
    public record DocumentoResumenResponse(
            UUID id,
            String numeroCompleto,
            String tipo,
            LocalDateTime fecha,
            BigDecimal importeTotal,
            String estado
    ) {}
}
