package com.bastard.isnotfound.service.ventas;

import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.enums.EstadoDespacho;
import com.bastard.isnotfound.model.facturacion.Comprobante;
import com.bastard.isnotfound.model.ventas.DetalleVenta;
import com.bastard.isnotfound.repository.facturacion.ComprobanteRepository;
import com.bastard.isnotfound.repository.facturacion.DetalleComprobanteRepository;
import com.bastard.isnotfound.repository.logistica.DetalleDevolucionRepository;
import com.bastard.isnotfound.repository.logistica.DetalleGuiaRemisionRepository;
import com.bastard.isnotfound.repository.ventas.DetalleVentaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SaldoVentaService {

    private final DetalleVentaRepository detalleVentaRepository;
    private final DetalleGuiaRemisionRepository detalleGuiaRemisionRepository;
    private final DetalleComprobanteRepository detalleComprobanteRepository;
    private final DetalleDevolucionRepository detalleDevolucionRepository;
    private final ComprobanteRepository comprobanteRepository;

    public record SaldoDetalleVenta(
            UUID detalleVentaId,
            UUID productoId,
            BigDecimal vendido,
            BigDecimal despachado,
            BigDecimal cancelado,
            BigDecimal pendiente,
            BigDecimal devuelto,
            BigDecimal devolvible,
            BigDecimal entregaNeta
    ) {}

    @Transactional(readOnly = true)
    public Map<UUID, Map<UUID, SaldoDetalleVenta>> consultarSaldos(Collection<UUID> ventaIds) {
        Map<UUID, Map<UUID, SaldoDetalleVenta>> resultado = new LinkedHashMap<>();
        if (ventaIds == null || ventaIds.isEmpty()) {
            return resultado;
        }
        for (UUID id : ventaIds) {
            resultado.put(id, new LinkedHashMap<>());
        }

        Map<UUID, BigDecimal> despachados = new HashMap<>();
        for (var p : detalleGuiaRemisionRepository.sumDespachadoAgrupadoByVentaIds(ventaIds)) {
            despachados.put(p.getDetalleVentaId(), p.getTotal() != null ? p.getTotal() : BigDecimal.ZERO);
        }
        Map<UUID, BigDecimal> cancelados = new HashMap<>();
        for (var p : detalleComprobanteRepository.sumCanceladoAgrupadoByVentaIds(ventaIds)) {
            cancelados.put(p.getDetalleVentaId(), p.getTotal() != null ? p.getTotal() : BigDecimal.ZERO);
        }
        Map<UUID, BigDecimal> devueltos = new HashMap<>();
        for (var p : detalleDevolucionRepository.sumDevueltoAgrupadoByVentaIds(ventaIds)) {
            devueltos.put(p.getDetalleVentaId(), p.getTotal() != null ? p.getTotal() : BigDecimal.ZERO);
        }

        for (UUID ventaId : ventaIds) {
            List<DetalleVenta> detalles = detalleVentaRepository.findByVentaId(ventaId);
            Map<UUID, SaldoDetalleVenta> mapaVenta = resultado.get(ventaId);
            for (DetalleVenta d : detalles) {
                BigDecimal vendido = d.getCantidad();
                BigDecimal despachado = despachados.getOrDefault(d.getId(), BigDecimal.ZERO);
                BigDecimal cancelado = cancelados.getOrDefault(d.getId(), BigDecimal.ZERO);
                BigDecimal pendiente = vendido.subtract(despachado).subtract(cancelado);
                if (pendiente.compareTo(BigDecimal.ZERO) < 0) {
                    throw new ReglaNegocioException("Inconsistencia de saldo pendiente negativo en detalle " + d.getId());
                }
                BigDecimal devuelto = devueltos.getOrDefault(d.getId(), BigDecimal.ZERO);
                BigDecimal devolvible = despachado.subtract(devuelto);
                if (devolvible.compareTo(BigDecimal.ZERO) < 0) {
                    throw new ReglaNegocioException("Inconsistencia de saldo devolvible negativo en detalle " + d.getId());
                }
                BigDecimal entregaNeta = devolvible;
                mapaVenta.put(d.getId(), new SaldoDetalleVenta(
                        d.getId(),
                        d.getProducto().getId(),
                        vendido,
                        despachado,
                        cancelado,
                        pendiente,
                        devuelto,
                        devolvible,
                        entregaNeta
                ));
            }
        }
        return resultado;
    }

    @Transactional(readOnly = true)
    public Map<UUID, SaldoDetalleVenta> consultarSaldos(UUID ventaId) {
        return consultarSaldos(List.of(ventaId)).getOrDefault(ventaId, Map.of());
    }

    public EstadoDespacho calcularEstado(Collection<SaldoDetalleVenta> saldos) {
        if (saldos == null || saldos.isEmpty()) {
            return EstadoDespacho.PENDIENTE_DESPACHO;
        }
        boolean hayPendiente = saldos.stream().anyMatch(s -> s.pendiente().compareTo(BigDecimal.ZERO) > 0);
        boolean hayDespacho = saldos.stream().anyMatch(s -> s.despachado().compareTo(BigDecimal.ZERO) > 0);
        boolean hayCancelacion = saldos.stream().anyMatch(s -> s.cancelado().compareTo(BigDecimal.ZERO) > 0);

        if (hayPendiente) {
            return hayDespacho ? EstadoDespacho.DESPACHO_PARCIAL : EstadoDespacho.PENDIENTE_DESPACHO;
        }
        if (!hayDespacho && hayCancelacion) {
            return EstadoDespacho.CANCELADA;
        }
        if (hayDespacho && hayCancelacion) {
            return EstadoDespacho.CERRADA_CON_CANCELACION;
        }
        return EstadoDespacho.DESPACHADA;
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularImporteVigente(UUID ventaId, BigDecimal importeOriginal) {
        Comprobante factura = comprobanteRepository.findByVentaId(ventaId)
                .orElseThrow(() -> new ReglaNegocioException(
                        "La venta " + ventaId + " no tiene factura asociada; inconsistencia histórica"));
        UUID facturaId = factura.getId();
        BigDecimal sumaNd = comprobanteRepository.sumTotalNotasByFacturaAndTipo(facturaId, "NOTA_DEBITO");
        BigDecimal sumaNc = comprobanteRepository.sumTotalNotasByFacturaAndTipo(facturaId, "NOTA_CREDITO");
        return factura.getImporteTotal().add(sumaNd).subtract(sumaNc);
    }
}
