package com.bastard.isnotfound.dto.compras.response;

import com.bastard.isnotfound.model.enums.EstadoPedido;
import com.bastard.isnotfound.model.enums.Moneda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record PedidoResponse(
        UUID id,
        UUID usuarioId,
        String usuarioNombre,
        UUID proveedorId,
        String proveedorRazonSocial,
        UUID serieId,
        String serie,
        Long correlativo,
        String numeroCompleto,
        LocalDateTime fechaRegistro,
        LocalDate fechaEstimada,
        EstadoPedido estado,
        Moneda moneda,
        BigDecimal tasaImpuesto,
        BigDecimal subtotal,
        BigDecimal descuentos,
        BigDecimal igv,
        BigDecimal otrosCargos,
        BigDecimal importeTotal,
        List<DetallePedidoResponse> detalles
) {}
