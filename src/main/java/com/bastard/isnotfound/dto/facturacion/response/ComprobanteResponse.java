package com.bastard.isnotfound.dto.facturacion.response;

import com.bastard.isnotfound.model.enums.Moneda;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ComprobanteResponse(
    UUID id,
    String tipoDocumento,
    String numeroCompleto,
    UUID serieId,
    Long correlativo,
    UUID ventaId,
    UUID comprobanteReferenciaId,
    LocalDateTime fechaEmision,
    Moneda moneda,
    BigDecimal subtotal,
    BigDecimal descuento,
    BigDecimal igv,
    BigDecimal otrosCargos,
    BigDecimal importeTotal,
    String motivo,
    String observaciones,
    String emisorRuc,
    String emisorRazonSocial,
    String emisorDireccion,
    String receptorRuc,
    String receptorRazonSocial,
    String receptorDireccion,
    UUID devolucionId,
    List<DetalleComprobanteResponse> detalles
) {}
