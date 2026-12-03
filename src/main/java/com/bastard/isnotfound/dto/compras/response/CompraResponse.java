package com.bastard.isnotfound.dto.compras.response;

import com.bastard.isnotfound.model.enums.Moneda;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record CompraResponse(
        UUID id,
        UUID usuarioId,
        String usuarioNombre,
        UUID pedidoId,
        UUID proveedorId,
        String proveedorRazonSocial,
        UUID serieId,
        String serie,
        Long correlativo,
        String numeroCompleto,
        LocalDateTime fechaRegistro,
        Moneda moneda,
        BigDecimal tasaImpuesto,
        BigDecimal subtotal,
        BigDecimal descuentos,
        BigDecimal igv,
        BigDecimal otrosCargos,
        BigDecimal importeTotal,
        List<DetalleCompraResponse> detalles,
        List<DistribucionProductoResponse> distribucionesPorProducto
) {
    public record DistribucionProductoResponse(
            UUID productoId,
            UUID almacenId,
            String almacenCodigo,
            BigDecimal cantidad
    ) {}
}
