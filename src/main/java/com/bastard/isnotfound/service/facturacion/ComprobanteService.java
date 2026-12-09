package com.bastard.isnotfound.service.facturacion;

import com.bastard.isnotfound.dto.facturacion.request.EmitirNotaRequest;
import com.bastard.isnotfound.dto.facturacion.response.ComprobanteResponse;
import com.bastard.isnotfound.dto.facturacion.response.DetalleComprobanteResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.empresa.Empresa;
import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.enums.MotivoNota;
import com.bastard.isnotfound.model.enums.TipoDocumento;
import com.bastard.isnotfound.model.facturacion.Comprobante;
import com.bastard.isnotfound.model.facturacion.DetalleComprobante;
import com.bastard.isnotfound.model.logistica.Devolucion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.model.ventas.DetalleVenta;
import com.bastard.isnotfound.model.ventas.Venta;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.facturacion.ComprobanteRepository;
import com.bastard.isnotfound.repository.facturacion.DetalleComprobanteRepository;
import com.bastard.isnotfound.repository.logistica.DetalleDevolucionRepository;
import com.bastard.isnotfound.repository.logistica.DevolucionRepository;
import com.bastard.isnotfound.repository.ventas.VentaRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.comun.CalculoImportesService;
import com.bastard.isnotfound.service.comun.DocumentoPdfService;
import com.bastard.isnotfound.service.empresa.SerieService;
import com.bastard.isnotfound.service.inventario.InventarioService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;
import com.bastard.isnotfound.service.ventas.SaldoVentaService;
import com.bastard.isnotfound.service.ventas.SaldoVentaService.SaldoDetalleVenta;
import lombok.RequiredArgsConstructor;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ComprobanteService {

    private final ComprobanteRepository comprobanteRepository;
    private final DetalleComprobanteRepository detalleComprobanteRepository;
    private final VentaRepository ventaRepository;
    private final ProductoRepository productoRepository;
    private final DevolucionRepository devolucionRepository;
    private final DetalleDevolucionRepository detalleDevolucionRepository;
    private final EmpresaRepository empresaRepository;
    private final SucursalRepository sucursalRepository;
    private final SerieService serieService;
    private final UsuarioActualService usuarioActualService;
    private final SaldoVentaService saldoVentaService;
    private final InventarioService inventarioService;
    private final CalculoImportesService calculoImportesService;
    private final AuditoriaService auditoriaService;
    private final DocumentoPdfService documentoPdfService;
    private final FechaPeruService fechaPeruService;

    @Transactional(propagation = Propagation.MANDATORY)
    public ComprobanteResponse emitirFacturaPorVenta(
            Venta venta,
            List<DetalleVenta> detallesVenta,
            Serie serieFactura,
            Usuario usuario) {

        if (comprobanteRepository.findByVentaId(venta.getId()).isPresent()) {
            throw new RecursoDuplicadoException("La venta ya tiene una factura emitida");
        }
        if (serieFactura == null) {
            throw new ReglaNegocioException("La serie de factura es obligatoria");
        }

        Empresa empresa = empresaRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("No existe configuración de empresa"));

        Long correlativo = serieService.generarSiguienteCorrelativo(
                serieFactura.getId(), TipoDocumento.FACTURA.name(), venta.getSerie().getSucursal().getId());

        Comprobante factura = new Comprobante();
        factura.setSerie(serieFactura);
        factura.setCorrelativo(correlativo);
        factura.setVenta(venta);
        factura.setUsuario(usuario);
        factura.setFechaEmision(fechaPeruService.ahora());
        factura.setMoneda(venta.getMoneda());
        factura.setSubtotal(venta.getSubtotal());
        factura.setDescuento(venta.getDescuento());
        factura.setIgv(venta.getIgv());
        factura.setOtrosCargos(venta.getOtrosCargos());
        factura.setImporteTotal(venta.getImporteTotal());

        factura.setEmisorRuc(empresa.getRuc());
        factura.setEmisorRazonSocial(empresa.getRazonSocial());
        factura.setEmisorDireccion(empresa.getDireccionFiscal());
        factura.setReceptorRuc(venta.getCliente().getRuc());
        factura.setReceptorRazonSocial(venta.getCliente().getRazonSocial());
        factura.setReceptorDireccion(venta.getCliente().getDireccion());

        Comprobante guardada = comprobanteRepository.save(factura);
        List<DetalleComprobante> detallesGuardados = new ArrayList<>();

        for (DetalleVenta dv : detallesVenta) {
            DetalleComprobante dc = new DetalleComprobante();
            dc.setComprobante(guardada);
            dc.setDetalleVenta(dv);
            dc.setCodigoProducto(dv.getProducto().getCodigoProducto());
            dc.setNombreProducto(dv.getProducto().getNombre());
            dc.setUnidadMedida(dv.getProducto().getUnidadMedida().getNombre());
            dc.setCantidad(dv.getCantidad());
            dc.setPrecioUnitario(dv.getPrecioUnitario());
            dc.setDescuento(dv.getDescuento());
            dc.setTipoAfeccion(dv.getTipoAfeccion());
            dc.setIgv(dv.getIgv());
            dc.setTotal(dv.getTotal());
            detallesGuardados.add(detalleComprobanteRepository.save(dc));
        }

        auditoriaService.registrarEvento(
                "VENTAS", "EMITIR_FACTURA", "Comprobante", guardada.getId().toString(),
                "Factura emitida " + serieFactura.getSerie() + "-" + String.format("%06d", correlativo));

        return mapToResponse(guardada, detallesGuardados);
    }

    @Transactional
    public ComprobanteResponse emitirNotaCredito(EmitirNotaRequest request) {
        return emitirNota(request, TipoDocumento.NOTA_CREDITO.name());
    }

    @Transactional
    public ComprobanteResponse emitirNotaDebito(EmitirNotaRequest request) {
        return emitirNota(request, TipoDocumento.NOTA_DEBITO.name());
    }

    private ComprobanteResponse emitirNota(EmitirNotaRequest request, String tipoEsperado) {
        MotivoNota motivoEnum;
        try {
            motivoEnum = MotivoNota.valueOf(request.motivo().trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw new ReglaNegocioException("Motivo de nota no válido: " + request.motivo());
        }

        if ("NOTA_CREDITO".equals(tipoEsperado)) {
            if (motivoEnum == MotivoNota.CARGOS_ADICIONALES) {
                throw new ReglaNegocioException("El motivo CARGOS_ADICIONALES solo aplica para Nota de Débito");
            }
        } else {
            if (motivoEnum != MotivoNota.CORRECCION_PRECIO && motivoEnum != MotivoNota.CARGOS_ADICIONALES) {
                throw new ReglaNegocioException("Motivo no válido para Nota de Débito: " + motivoEnum);
            }
        }

        // Validar ausencia de duplicados de detalleFacturaId y compatibilidad de entrada antes de bloquear/escribir
        Set<UUID> detalleIdsUnicos = new HashSet<>();
        if (request.detalles() != null) {
            for (var detReq : request.detalles()) {
                if (detReq.detalleFacturaId() == null) {
                    throw new ReglaNegocioException("Cada línea debe referenciar un detalleFacturaId");
                }
                if (!detalleIdsUnicos.add(detReq.detalleFacturaId())) {
                    throw new ReglaNegocioException("No se permiten líneas duplicadas para el mismo detalleFacturaId: " + detReq.detalleFacturaId());
                }
            }
        }

        if (motivoEnum == MotivoNota.ANULACION_OPERACION || motivoEnum == MotivoNota.CARGOS_ADICIONALES) {
            if (request.detalles() != null && !request.detalles().isEmpty()) {
                throw new ReglaNegocioException("El motivo " + motivoEnum + " no admite detalles manuales");
            }
        } else {
            if (request.detalles() == null || request.detalles().isEmpty()) {
                throw new ReglaNegocioException("Debe indicar los detalles afectados para el motivo " + motivoEnum);
            }
        }

        if (motivoEnum != MotivoNota.DEVOLUCION && request.devolucionId() != null) {
            throw new ReglaNegocioException("Solo el motivo DEVOLUCION admite devolucionId");
        }
        if (motivoEnum != MotivoNota.CARGOS_ADICIONALES && request.otrosCargos() != null
                && request.otrosCargos().compareTo(BigDecimal.ZERO) > 0) {
            throw new ReglaNegocioException("Solo CARGOS_ADICIONALES admite otrosCargos positivos en la solicitud");
        }
        calculoImportesService.validarEscala(request.otrosCargos(), 2, "otrosCargos");

        // Lectura inicial sin bloqueo para respetar orden global: Venta -> Factura -> Devolución -> Productos -> Sucursal -> Serie
        Comprobante refInicial = comprobanteRepository.findByIdAndSerieSucursalId(request.facturaId(), usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Factura de referencia no encontrada"));
        if (refInicial.getVenta() == null || !"FACTURA".equalsIgnoreCase(refInicial.getSerie().getTipoDocumento())) {
            throw new ReglaNegocioException("Las notas solo pueden emitirse sobre una FACTURA de venta");
        }

        Venta venta = ventaRepository.findByIdForUpdate(refInicial.getVenta().getId()).filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("Venta asociada no encontrada"));
        Comprobante factura = comprobanteRepository.findByIdForUpdate(request.facturaId()).filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                .orElseThrow(() -> new RecursoNoEncontradoException("Factura de referencia no encontrada"));

        Devolucion devolucion = null;
        if (motivoEnum == MotivoNota.DEVOLUCION) {
            if (request.devolucionId() == null) {
                throw new ReglaNegocioException("Una Nota de Crédito por DEVOLUCION requiere devolucionId");
            }
            devolucion = devolucionRepository.findByIdForUpdate(request.devolucionId()).filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId()))
                    .orElseThrow(() -> new RecursoNoEncontradoException("Devolución no encontrada"));
            if (!devolucion.getVenta().getId().equals(venta.getId())) {
                throw new ReglaNegocioException("La devolución indicada no pertenece a la venta de la factura");
            }
        }

        Usuario usuario = usuarioActualService.obtenerUsuario();
        Map<UUID, SaldoDetalleVenta> saldos = saldoVentaService.consultarSaldos(venta.getId());
        BigDecimal importeVigenteActual = saldoVentaService.calcularImporteVigente(venta.getId(), factura.getImporteTotal());

        List<DetalleComprobante> detallesFactura = detalleComprobanteRepository.findByComprobanteId(factura.getId());
        Map<UUID, DetalleComprobante> mapaDetallesFactura = new HashMap<>();
        for (DetalleComprobante df : detallesFactura) {
            mapaDetallesFactura.put(df.getId(), df);
        }

        // Construir líneas en memoria y validar todos los saldos por detalle antes de persistir
        List<DetalleComprobante> detallesPorGuardar = new ArrayList<>();
        Map<UUID, BigDecimal> reservasALiberarPorProducto = new TreeMap<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuentoTotal = BigDecimal.ZERO;
        BigDecimal igvTotal = BigDecimal.ZERO;
        BigDecimal otrosCargos = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;

        if (motivoEnum == MotivoNota.ANULACION_OPERACION) {
            boolean huboDespacho = saldos.values().stream().anyMatch(s -> s.despachado().compareTo(BigDecimal.ZERO) > 0);
            if (huboDespacho) {
                throw new ReglaNegocioException("No se puede emitir ANULACION_OPERACION porque ya existen despachos; use CANCELACION_PARCIAL");
            }
            boolean hayPendiente = saldos.values().stream().anyMatch(s -> s.pendiente().compareTo(BigDecimal.ZERO) > 0);
            if (!hayPendiente || importeVigenteActual.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ReglaNegocioException("La factura no tiene saldo pendiente para anular");
            }

            BigDecimal ndCargos = comprobanteRepository.sumOtrosCargosByFacturaAndTipo(factura.getId(), "NOTA_DEBITO");
            BigDecimal ncCargos = comprobanteRepository.sumOtrosCargosByFacturaAndTipo(factura.getId(), "NOTA_CREDITO");
            otrosCargos = factura.getOtrosCargos().add(ndCargos).subtract(ncCargos).setScale(2, RoundingMode.HALF_UP);
            if (otrosCargos.compareTo(BigDecimal.ZERO) < 0) {
                throw new ReglaNegocioException("Saldo de cargos inconsistente para anulación total");
            }

            for (DetalleComprobante df : detallesFactura) {
                var s = saldos.get(df.getDetalleVenta().getId());
                if (s != null && s.pendiente().compareTo(BigDecimal.ZERO) > 0) {
                    DetalleComprobante dc = construirLineaPorCantidad(
                            df, s.pendiente(), s.pendiente().compareTo(df.getCantidad()) == 0, factura.getId());
                    detallesPorGuardar.add(dc);
                    BigDecimal brutoLinea = dc.getTotal().subtract(dc.getIgv()).add(dc.getDescuento());
                    subtotal = subtotal.add(brutoLinea);
                    descuentoTotal = descuentoTotal.add(dc.getDescuento());
                    igvTotal = igvTotal.add(dc.getIgv());
                    total = total.add(dc.getTotal());
                    reservasALiberarPorProducto.merge(s.productoId(), s.pendiente(), BigDecimal::add);
                }
            }
            total = total.add(otrosCargos);
            if (total.compareTo(importeVigenteActual) != 0) {
                throw new ReglaNegocioException("La anulación total no concilia con el saldo económico vigente (" + importeVigenteActual + ") debido a notas monetarias previas");
            }
        } else if (motivoEnum == MotivoNota.CARGOS_ADICIONALES) {
            if (request.otrosCargos() == null || request.otrosCargos().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ReglaNegocioException("CARGOS_ADICIONALES requiere otrosCargos mayor a cero");
            }
            otrosCargos = request.otrosCargos().setScale(2, RoundingMode.HALF_UP);
            total = otrosCargos;
        } else {
            for (var detReq : request.detalles()) {
                DetalleComprobante df = mapaDetallesFactura.get(detReq.detalleFacturaId());
                if (df == null) {
                    throw new ReglaNegocioException("El detalle indicado no pertenece a la factura: " + detReq.detalleFacturaId());
                }

                DetalleComprobante dc = new DetalleComprobante();
                dc.setDetalleReferencia(df);
                dc.setCodigoProducto(df.getCodigoProducto());
                dc.setNombreProducto(df.getNombreProducto());
                dc.setUnidadMedida(df.getUnidadMedida());
                dc.setTipoAfeccion(df.getTipoAfeccion());

                if (motivoEnum == MotivoNota.CANCELACION_PARCIAL) {
                    if (detReq.cantidad() == null || detReq.cantidad().compareTo(BigDecimal.ZERO) <= 0) {
                        throw new ReglaNegocioException("CANCELACION_PARCIAL requiere cantidad positiva");
                    }
                    calculoImportesService.validarEscala(detReq.cantidad(), 3, "cantidad");
                    if (detReq.montoAjuste() != null) {
                        throw new ReglaNegocioException("CANCELACION_PARCIAL no admite montoAjuste");
                    }
                    var s = saldos.get(df.getDetalleVenta().getId());
                    if (s == null || s.pendiente().compareTo(detReq.cantidad()) < 0) {
                        throw new ReglaNegocioException("La cantidad a cancelar excede el pendiente de " + df.getNombreProducto());
                    }
                    dc = construirLineaPorCantidad(df, detReq.cantidad(), false, factura.getId());
                    BigDecimal brutoLinea = dc.getTotal().subtract(dc.getIgv()).add(dc.getDescuento());
                    subtotal = subtotal.add(brutoLinea);
                    descuentoTotal = descuentoTotal.add(dc.getDescuento());
                    igvTotal = igvTotal.add(dc.getIgv());
                    total = total.add(dc.getTotal());
                    reservasALiberarPorProducto.merge(s.productoId(), detReq.cantidad(), BigDecimal::add);
                } else if (motivoEnum == MotivoNota.DEVOLUCION) {
                    if (detReq.cantidad() == null || detReq.cantidad().compareTo(BigDecimal.ZERO) <= 0) {
                        throw new ReglaNegocioException("DEVOLUCION requiere cantidad positiva");
                    }
                    calculoImportesService.validarEscala(detReq.cantidad(), 3, "cantidad");
                    if (detReq.montoAjuste() != null) {
                        throw new ReglaNegocioException("DEVOLUCION no admite montoAjuste");
                    }
                    UUID dvId = df.getDetalleVenta().getId();
                    BigDecimal recibida = detalleDevolucionRepository.findByDevolucionId(devolucion.getId()).stream()
                            .filter(dd -> dd.getDetalleVenta().getId().equals(dvId))
                            .map(dd -> dd.getCantidadRecibida())
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal yaAcreditada = detalleComprobanteRepository
                            .sumDevueltoAcreditadoByDevolucionAndDetalleVenta(devolucion.getId(), dvId);
                    if (recibida.subtract(yaAcreditada).compareTo(detReq.cantidad()) < 0) {
                        throw new ReglaNegocioException("Cantidad a acreditar excede lo recibido no acreditado para " + df.getNombreProducto());
                    }
                    dc = construirLineaPorCantidad(df, detReq.cantidad(), false, factura.getId());
                    BigDecimal brutoLinea = dc.getTotal().subtract(dc.getIgv()).add(dc.getDescuento());
                    subtotal = subtotal.add(brutoLinea);
                    descuentoTotal = descuentoTotal.add(dc.getDescuento());
                    igvTotal = igvTotal.add(dc.getIgv());
                    total = total.add(dc.getTotal());
                } else {
                    if (detReq.cantidad() != null) {
                        throw new ReglaNegocioException("Una nota monetaria (" + motivoEnum + ") no admite cantidad");
                    }
                    if (detReq.montoAjuste() == null || detReq.montoAjuste().compareTo(BigDecimal.ZERO) <= 0) {
                        throw new ReglaNegocioException("El monto de ajuste debe ser mayor a cero");
                    }
                    calculoImportesService.validarEscala(detReq.montoAjuste(), 2, "montoAjuste");
                    BigDecimal neto = detReq.montoAjuste().setScale(2, RoundingMode.HALF_UP);
                    BigDecimal tasa = calculoImportesService.tasaPorAfeccion(df.getTipoAfeccion());
                    BigDecimal igvLinea = neto.multiply(tasa).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal totalLinea = neto.add(igvLinea).setScale(2, RoundingMode.HALF_UP);

                    if ("NOTA_CREDITO".equals(tipoEsperado)) {
                        BigDecimal saldoLinea = calcularSaldoMonetarioLinea(df);
                        if (totalLinea.compareTo(saldoLinea) > 0) {
                            throw new ReglaNegocioException("El ajuste de la línea (" + totalLinea + ") excede su saldo disponible (" + saldoLinea + ")");
                        }
                    }

                    dc.setCantidad(BigDecimal.ZERO);
                    dc.setPrecioUnitario(neto);
                    dc.setDescuento(BigDecimal.ZERO);
                    dc.setIgv(igvLinea);
                    dc.setTotal(totalLinea);
                    subtotal = subtotal.add(neto);
                    igvTotal = igvTotal.add(igvLinea);
                    total = total.add(totalLinea);
                }
                detallesPorGuardar.add(dc);
            }
        }

        if ("NOTA_CREDITO".equals(tipoEsperado) && total.compareTo(importeVigenteActual) > 0) {
            throw new ReglaNegocioException("El importe de la Nota de Crédito (" + total + ") excede el saldo vigente acreditable (" + importeVigenteActual + ")");
        }

        // Orden 2b: Productos (si libera reserva) en orden UUID
        Map<UUID, Producto> productosParaLiberar = new LinkedHashMap<>();
        for (UUID prodId : reservasALiberarPorProducto.keySet()) {
            productosParaLiberar.put(prodId, productoRepository.findByIdForUpdate(prodId)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado")));
        }

        // Orden 3: Sucursal
        Sucursal sucursal = sucursalRepository.findByIdForUpdate(factura.getSerie().getSucursal().getId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Sucursal no encontrada"));
        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException("La sucursal emisora de la factura está inactiva");
        }

        // Orden 4: Serie
        Serie serieNota = serieService.resolverSerie(tipoEsperado, sucursal.getId());
        Long nuevoCorrelativo = serieService.generarSiguienteCorrelativo(
                serieNota.getId(), tipoEsperado, sucursal.getId());

        // Orden 5: Persistir cabecera, detalles, liberar reservas y auditar
        Comprobante nota = new Comprobante();
        nota.setSerie(serieNota);
        nota.setCorrelativo(nuevoCorrelativo);
        nota.setComprobanteReferencia(factura);
        nota.setUsuario(usuario);
        nota.setFechaEmision(fechaPeruService.ahora());
        nota.setMoneda(factura.getMoneda());
        nota.setMotivo(motivoEnum.name());
        nota.setObservaciones(request.observaciones());
        nota.setDevolucion(devolucion);
        nota.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
        nota.setDescuento(descuentoTotal.setScale(2, RoundingMode.HALF_UP));
        nota.setIgv(igvTotal.setScale(2, RoundingMode.HALF_UP));
        nota.setOtrosCargos(otrosCargos.setScale(2, RoundingMode.HALF_UP));
        nota.setImporteTotal(total.setScale(2, RoundingMode.HALF_UP));
        nota.setEmisorRuc(factura.getEmisorRuc());
        nota.setEmisorRazonSocial(factura.getEmisorRazonSocial());
        nota.setEmisorDireccion(factura.getEmisorDireccion());
        nota.setReceptorRuc(factura.getReceptorRuc());
        nota.setReceptorRazonSocial(factura.getReceptorRazonSocial());
        nota.setReceptorDireccion(factura.getReceptorDireccion());

        Comprobante guardada = comprobanteRepository.save(nota);
        List<DetalleComprobante> detallesGuardados = new ArrayList<>();
        for (DetalleComprobante dc : detallesPorGuardar) {
            dc.setComprobante(guardada);
            detallesGuardados.add(detalleComprobanteRepository.save(dc));
        }

        for (var entry : reservasALiberarPorProducto.entrySet()) {
            inventarioService.liberarReserva(productosParaLiberar.get(entry.getKey()), entry.getValue());
        }

        auditoriaService.registrarEvento(
                "VENTAS", "EMITIR_" + tipoEsperado, "Comprobante", guardada.getId().toString(),
                tipoEsperado + " emitida (" + motivoEnum + "): " + serieNota.getSerie() + "-" + String.format("%06d", nuevoCorrelativo));

        return mapToResponse(guardada, detallesGuardados);
    }

    private BigDecimal calcularSaldoMonetarioLinea(DetalleComprobante df) {
        BigDecimal ndTotal = detalleComprobanteRepository.sumTotalPorDetalleFacturaYTipo(df.getId(), "NOTA_DEBITO");
        BigDecimal ncTotal = detalleComprobanteRepository.sumTotalPorDetalleFacturaYTipo(df.getId(), "NOTA_CREDITO");
        return df.getTotal().add(ndTotal).subtract(ncTotal);
    }

    private DetalleComprobante construirLineaPorCantidad(
            DetalleComprobante df,
            BigDecimal cantidad,
            boolean esTotalCompleto,
            UUID facturaId) {

        BigDecimal saldoLinea = calcularSaldoMonetarioLinea(df);
        var ncPrev = detalleComprobanteRepository.sumComponentesPorDetalleFacturaYTipo(df.getId(), "NOTA_CREDITO");
        BigDecimal cantNcPrev = ncPrev != null && ncPrev.getCantidad() != null ? ncPrev.getCantidad() : BigDecimal.ZERO;

        BigDecimal descLinea;
        BigDecimal igvLinea;
        BigDecimal totalLinea;

        if (esTotalCompleto && cantNcPrev.compareTo(BigDecimal.ZERO) == 0) {
            descLinea = df.getDescuento();
            igvLinea = df.getIgv();
            totalLinea = df.getTotal();
        } else if (cantNcPrev.add(cantidad).compareTo(df.getCantidad()) == 0) {
            // Última porción: consumir residuo exacto respecto al original
            BigDecimal descPrev = ncPrev != null && ncPrev.getDescuento() != null ? ncPrev.getDescuento() : BigDecimal.ZERO;
            BigDecimal igvPrev = ncPrev != null && ncPrev.getIgv() != null ? ncPrev.getIgv() : BigDecimal.ZERO;
            BigDecimal totalPrev = ncPrev != null && ncPrev.getTotal() != null ? ncPrev.getTotal() : BigDecimal.ZERO;
            descLinea = df.getDescuento().subtract(descPrev).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            igvLinea = df.getIgv().subtract(igvPrev).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            totalLinea = df.getTotal().subtract(totalPrev).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        } else {
            BigDecimal proporcion = cantidad.divide(df.getCantidad(), 10, RoundingMode.HALF_UP);
            descLinea = df.getDescuento().multiply(proporcion).setScale(2, RoundingMode.HALF_UP);
            igvLinea = df.getIgv().multiply(proporcion).setScale(2, RoundingMode.HALF_UP);
            totalLinea = df.getTotal().multiply(proporcion).setScale(2, RoundingMode.HALF_UP);
        }

        if (totalLinea.compareTo(saldoLinea) > 0) {
            throw new ReglaNegocioException("El importe calculado para " + df.getNombreProducto()
                    + " (" + totalLinea + ") excede el saldo disponible de la línea (" + saldoLinea + ")");
        }

        DetalleComprobante dc = new DetalleComprobante();
        dc.setDetalleReferencia(df);
        dc.setCodigoProducto(df.getCodigoProducto());
        dc.setNombreProducto(df.getNombreProducto());
        dc.setUnidadMedida(df.getUnidadMedida());
        dc.setTipoAfeccion(df.getTipoAfeccion());
        dc.setCantidad(cantidad);
        dc.setPrecioUnitario(df.getPrecioUnitario());
        dc.setDescuento(descLinea);
        dc.setIgv(igvLinea);
        dc.setTotal(totalLinea);
        return dc;
    }

    @Transactional(readOnly = true)
    public ComprobanteResponse obtenerPorId(UUID id) {
        Comprobante c = comprobanteRepository.findByIdAndSerieSucursalId(id, usuarioActualService.obtenerSucursalId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Comprobante no encontrado con ID: " + id));
        return mapToResponse(c, detalleComprobanteRepository.findByComprobanteId(c.getId()));
    }

    @Transactional(readOnly = true)
    public List<ComprobanteResponse> listarPorVenta(UUID ventaId) {
        return comprobanteRepository.findAllRelacionadosAVenta(ventaId).stream().filter(doc -> usuarioActualService.pertenece(doc.getSerie().getSucursal().getId())).toList().stream()
                .map(c -> mapToResponse(c, detalleComprobanteRepository.findByComprobanteId(c.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] generarPdfSimulado(UUID id) {
        return documentoPdfService.generarPdfComprobante(obtenerPorId(id));
    }

    public ComprobanteResponse mapToResponse(Comprobante c, List<DetalleComprobante> detalles) {
        String numCompleto = c.getSerie().getSerie() + "-" + String.format("%06d", c.getCorrelativo());
        List<DetalleComprobanteResponse> dets = detalles.stream()
                .map(d -> new DetalleComprobanteResponse(
                        d.getId(),
                        d.getDetalleVenta() != null ? d.getDetalleVenta().getId() : null,
                        d.getDetalleReferencia() != null ? d.getDetalleReferencia().getId() : null,
                        d.getCodigoProducto(),
                        d.getNombreProducto(),
                        d.getUnidadMedida(),
                        d.getCantidad(),
                        d.getPrecioUnitario(),
                        d.getDescuento(),
                        d.getTipoAfeccion(),
                        d.getIgv(),
                        d.getTotal()
                )).toList();

        return new ComprobanteResponse(
                c.getId(),
                c.getSerie().getTipoDocumento(),
                numCompleto,
                c.getSerie().getId(),
                c.getCorrelativo(),
                c.getVenta() != null ? c.getVenta().getId() : null,
                c.getComprobanteReferencia() != null ? c.getComprobanteReferencia().getId() : null,
                c.getFechaEmision(),
                c.getMoneda(),
                c.getSubtotal(),
                c.getDescuento(),
                c.getIgv(),
                c.getOtrosCargos(),
                c.getImporteTotal(),
                c.getMotivo(),
                c.getObservaciones(),
                c.getEmisorRuc(),
                c.getEmisorRazonSocial(),
                c.getEmisorDireccion(),
                c.getReceptorRuc(),
                c.getReceptorRazonSocial(),
                c.getReceptorDireccion(),
                c.getDevolucion() != null ? c.getDevolucion().getId() : null,
                dets
        );
    }
}
