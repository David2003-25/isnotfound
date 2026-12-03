package com.bastard.isnotfound.service.inventario;

import com.bastard.isnotfound.dto.inventario.request.RegistrarAjusteInventarioRequest;
import com.bastard.isnotfound.dto.inventario.response.KardexMovimientoResponse;
import com.bastard.isnotfound.dto.inventario.response.StockAlmacenResponse;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.inventario.Almacen;
import com.bastard.isnotfound.model.inventario.MovimientoInventario;
import com.bastard.isnotfound.model.inventario.ProductoAlmacen;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.inventario.MovimientoInventarioRepository;
import com.bastard.isnotfound.repository.inventario.ProductoAlmacenRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.tiempo.FechaPeruService;
import com.bastard.isnotfound.service.notificaciones.NotificacionService;
import com.bastard.isnotfound.service.seguridad.UsuarioActualService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class InventarioService {

    private final com.bastard.isnotfound.repository.inventario.ProductoSucursalRepository productoSucursalRepository;
    private final ProductoAlmacenRepository productoAlmacenRepository;
    private final MovimientoInventarioRepository movimientoInventarioRepository;
    private final ProductoRepository productoRepository;
    private final AlmacenRepository almacenRepository;
    private final SucursalRepository sucursalRepository;
    private final UsuarioActualService usuarioActualService;
    private final AuditoriaService auditoriaService;
    private final FechaPeruService fechaPeruService;
    private final NotificacionService notificacionService;

    // El bloqueo de Producto existente serializa la creación y mutación de la fila local.
    private com.bastard.isnotfound.model.inventario.ProductoSucursal local(Producto producto) {
        var sucursal = usuarioActualService.obtenerSucursal();
        return productoSucursalRepository.findByProductoIdAndSucursalId(producto.getId(), sucursal.getId()).orElseGet(() -> {
            var fila = new com.bastard.isnotfound.model.inventario.ProductoSucursal();
            fila.setProducto(producto); fila.setSucursal(sucursal);
            return fila;
        });
    }
    public BigDecimal reservaLocal(Producto producto) { return local(producto).getStockReservado(); }
    public BigDecimal minimoLocal(Producto producto) { return local(producto).getStockMinimo(); }
    @Transactional
    public void configurarMinimo(Producto producto, BigDecimal minimo) {
        var fila = local(producto); fila.setStockMinimo(minimo); productoSucursalRepository.save(fila);
    }
    private void guardarReserva(Producto producto, BigDecimal reserva) {
        var fila = local(producto); fila.setStockReservado(reserva); productoSucursalRepository.save(fila);
    }
    private void validarAlmacen(UUID id) {
        usuarioActualService.validarSucursal(almacenRepository.findSucursalIdByAlmacenId(id)
            .orElseThrow(() -> new RecursoNoEncontradoException("Almacén no encontrado")));
    }
    public boolean tieneFisicoEnEmpresa(Producto producto) {
        return productoAlmacenRepository.sumStockFisicoActivoByProductoId(producto.getId()).compareTo(BigDecimal.ZERO) > 0;
    }
    public boolean tieneReservaEnEmpresa(Producto producto) {
        return productoSucursalRepository.existsByProductoIdAndStockReservadoGreaterThan(producto.getId(), BigDecimal.ZERO);
    }

    public record StockSucursal(
            UUID productoId,
            BigDecimal fisico,
            BigDecimal reservado,
            BigDecimal revision,
            BigDecimal disponible,
            BigDecimal minimo) {
    }

    public Map<UUID, StockSucursal> consultarStocksSucursal(Collection<Producto> productos) {
        if (productos == null || productos.isEmpty()) {
            return Collections.emptyMap();
        }
        List<UUID> ids = productos.stream().map(Producto::getId).toList();
        UUID sucursalId = usuarioActualService.obtenerSucursalId();
        List<ProductoAlmacenRepository.StockGlobalProjection> proyecciones = productoAlmacenRepository
                .stocksLocales(ids, sucursalId);
        Map<UUID, com.bastard.isnotfound.model.inventario.ProductoSucursal> locales = new HashMap<>();
        for (var fila : productoSucursalRepository.findBySucursalIdAndProductoIdIn(sucursalId, ids)) {
            locales.put(fila.getProducto().getId(), fila);
        }
        Map<UUID, ProductoAlmacenRepository.StockGlobalProjection> mapaProy = new HashMap<>();
        for (var p : proyecciones) {
            mapaProy.put(p.getProductoId(), p);
        }
        Map<UUID, StockSucursal> resultado = new HashMap<>();
        for (Producto prod : productos) {
            var proy = mapaProy.get(prod.getId());
            BigDecimal fisico = proy != null && proy.getStockFisico() != null ? proy.getStockFisico() : BigDecimal.ZERO;
            BigDecimal revision = proy != null && proy.getStockRevision() != null ? proy.getStockRevision()
                    : BigDecimal.ZERO;
            var local = locales.get(prod.getId());
            BigDecimal reservado = local != null ? local.getStockReservado() : BigDecimal.ZERO;
            BigDecimal minimo = local != null ? local.getStockMinimo() : BigDecimal.ZERO;
            BigDecimal disponible = fisico.subtract(reservado).subtract(revision);
            resultado.put(prod.getId(), new StockSucursal(prod.getId(), fisico, reservado, revision, disponible, minimo));
        }
        return resultado;
    }

    // Precondición: el llamador ya bloqueó Producto, Sucursal y Almacen.
    // Si la fila no existe, el bloqueo de sus padres protege la creación concurrente.
    @Transactional(propagation = Propagation.MANDATORY)
    public ProductoAlmacen obtenerOCrearProductoAlmacen(UUID almacenId, UUID productoId) {
        validarAlmacen(almacenId);
        return productoAlmacenRepository.findByAlmacenIdAndProductoIdForUpdate(almacenId, productoId)
                .orElseGet(() -> {
                    Almacen almacen = almacenRepository.findById(almacenId)
                            .orElseThrow(() -> new RecursoNoEncontradoException(
                                    "Almacén no encontrado con ID: " + almacenId));
                    if (!Boolean.TRUE.equals(almacen.getEstado())) {
                        throw new ReglaNegocioException("El almacén no está activo");
                    }
                    Producto producto = productoRepository.findById(productoId)
                            .orElseThrow(() -> new RecursoNoEncontradoException(
                                    "Producto no encontrado con ID: " + productoId));

                    ProductoAlmacen nuevo = new ProductoAlmacen();
                    nuevo.setAlmacen(almacen);
                    nuevo.setProducto(producto);
                    nuevo.setStockFisico(BigDecimal.ZERO);
                    nuevo.setStockRevision(BigDecimal.ZERO);
                    return productoAlmacenRepository.save(nuevo);
                });
    }

    @Transactional
    public KardexMovimientoResponse registrarAjuste(RegistrarAjusteInventarioRequest request) {
        validarAlmacen(request.almacenId());
        String tipo = request.tipo().trim().toUpperCase();
        if (!"EN".equals(tipo) && !"SA".equals(tipo)) {
            throw new ReglaNegocioException("El tipo de ajuste debe ser 'EN' (Entrada) o 'SA' (Salida)");
        }
        if (request.cantidad() == null || request.cantidad().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La cantidad debe ser mayor a cero");
        }

        if (Math.max(0, request.cantidad().stripTrailingZeros().scale()) > 3) {
            throw new ReglaNegocioException("La cantidad del ajuste admite como máximo 3 decimales");
        }

        Usuario usuario = usuarioActualService.obtenerUsuario();
        Producto producto = productoRepository.findByIdForUpdate(request.productoId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Producto no encontrado con ID: " + request.productoId()));
        UUID sucursalId = almacenRepository.findSucursalIdByAlmacenId(request.almacenId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Almacén no encontrado con ID: " + request.almacenId()));
        var sucursal = sucursalRepository.findByIdForUpdate(sucursalId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Sucursal no encontrada con ID: " + sucursalId));
        if (!Boolean.TRUE.equals(sucursal.getEstado())) {
            throw new ReglaNegocioException("La sucursal del almacén no está activa");
        }
        Almacen almacen = almacenRepository.findByIdForUpdate(request.almacenId())
                .orElseThrow(
                        () -> new RecursoNoEncontradoException("Almacén no encontrado con ID: " + request.almacenId()));
        if (!Boolean.TRUE.equals(almacen.getEstado())) {
            throw new ReglaNegocioException("El almacén no está activo");
        }

        ProductoAlmacen pa = obtenerOCrearProductoAlmacen(almacen.getId(), producto.getId());

        BigDecimal stockInicial = pa.getStockFisico();
        BigDecimal disponibleAntes = calcularStockDisponibleSucursal(producto);
        BigDecimal stockResultante;

        if ("EN".equals(tipo)) {
            stockResultante = stockInicial.add(request.cantidad());
            pa.setStockFisico(stockResultante);
        } else {
            BigDecimal utilizableLocal = stockInicial.subtract(pa.getStockRevision());
            if (utilizableLocal.compareTo(request.cantidad()) < 0) {
                throw new ReglaNegocioException(
                        "Stock utilizable insuficiente en el almacén para realizar el ajuste de salida");
            }
            if (disponibleAntes.compareTo(request.cantidad()) < 0) {
                throw new ReglaNegocioException(
                        "Stock disponible de la sucursal insuficiente (respetando reservas) para realizar el ajuste de salida");
            }
            stockResultante = stockInicial.subtract(request.cantidad());
            pa.setStockFisico(stockResultante);
        }

        productoAlmacenRepository.save(pa);
        if ("SA".equals(tipo)) {
            BigDecimal disponibleDespues = disponibleAntes.subtract(request.cantidad());
            boolean activo = Boolean.TRUE.equals(producto.getEstado());
            notificacionService.notificarCruceStockBajo(
                    producto,
                    NotificacionService.estaBajo(activo, disponibleAntes, minimoLocal(producto)),
                    NotificacionService.estaBajo(activo, disponibleDespues, minimoLocal(producto)),
                    disponibleDespues, minimoLocal(producto));
        }

        String descCompleta = request.motivo().trim() +
                (request.descripcion() != null && !request.descripcion().isBlank()
                        ? " - " + request.descripcion().trim()
                        : "");

        MovimientoInventario movimiento = new MovimientoInventario();
        movimiento.setProductoAlmacen(pa);
        movimiento.setUsuario(usuario);
        movimiento.setFechaMovimiento(fechaPeruService.ahora());
        movimiento.setTipo(tipo);
        movimiento.setOrigenTipo("AJUSTE");
        movimiento.setDocumentoOrigenId(UUID.randomUUID());
        movimiento.setStockInicial(stockInicial);
        movimiento.setCantidad(request.cantidad());
        movimiento.setStockResultante(stockResultante);
        movimiento.setDescripcion(descCompleta);

        MovimientoInventario guardado = movimientoInventarioRepository.save(movimiento);
        auditoriaService.registrarEvento(
                usuario, usuarioActualService.obtenerSesion(),
                "ALMACENES", "AJUSTE_" + tipo, "MovimientoInventario", guardado.getId().toString(),
                "Ajuste " + tipo + " de " + request.cantidad() + " en almacén " + almacen.getCodigo() + " ("
                        + descCompleta + ")");
        return convertirKardexAResponse(guardado);
    }

    public BigDecimal calcularStockFisicoSucursal(UUID productoId) {
        return productoAlmacenRepository.fisicoLocal(productoId, usuarioActualService.obtenerSucursalId());
    }

    public BigDecimal calcularStockRevisionSucursal(UUID productoId) {
        return productoAlmacenRepository.revisionLocal(productoId, usuarioActualService.obtenerSucursalId());
    }

    public BigDecimal calcularStockDisponibleSucursal(Producto producto) {
        BigDecimal fisico = calcularStockFisicoSucursal(producto.getId());
        BigDecimal revision = calcularStockRevisionSucursal(producto.getId());
        BigDecimal reservado = reservaLocal(producto);
        return fisico.subtract(reservado).subtract(revision);
    }

    @Transactional
    public void entradaCompra(UUID almacenId, UUID productoId, BigDecimal cantidad, UUID documentoOrigenId,
            Usuario usuario, String descripcion) {
        if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La cantidad de entrada debe ser mayor a cero");
        }
        ProductoAlmacen pa = obtenerOCrearProductoAlmacen(almacenId, productoId);
        if (!Boolean.TRUE.equals(pa.getAlmacen().getEstado())) {
            throw new ReglaNegocioException("El almacén destino no está activo");
        }
        BigDecimal stockInicial = pa.getStockFisico();
        BigDecimal stockResultante = stockInicial.add(cantidad);
        pa.setStockFisico(stockResultante);
        productoAlmacenRepository.save(pa);

        registrarMovimiento(pa, usuario, "EN", "COMPRA", documentoOrigenId, stockInicial, cantidad, stockResultante,
                descripcion);
    }

    @Transactional
    public void reservarVenta(Producto producto, BigDecimal cantidad) {
        if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La cantidad a reservar debe ser mayor a cero");
        }
        BigDecimal disponible = calcularStockDisponibleSucursal(producto);
        if (disponible.compareTo(cantidad) < 0) {
            throw new ReglaNegocioException("Stock disponible insuficiente para el producto: " + producto.getNombre());
        }
        BigDecimal reservadoActual = reservaLocal(producto);
        guardarReserva(producto, reservadoActual.add(cantidad));
        BigDecimal disponibleDespues = disponible.subtract(cantidad);
        boolean activo = Boolean.TRUE.equals(producto.getEstado());
        notificacionService.notificarCruceStockBajo(
                producto,
                NotificacionService.estaBajo(activo, disponible, minimoLocal(producto)),
                NotificacionService.estaBajo(activo, disponibleDespues, minimoLocal(producto)),
                disponibleDespues, minimoLocal(producto));
    }

    @Transactional
    public void liberarReserva(Producto producto, BigDecimal cantidad) {
        if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La cantidad a liberar debe ser mayor a cero");
        }
        BigDecimal reservadoActual = reservaLocal(producto);
        if (reservadoActual.compareTo(cantidad) < 0) {
            throw new ReglaNegocioException(
                    "Reserva insuficiente para liberar en el producto: " + producto.getNombre());
        }
        guardarReserva(producto, reservadoActual.subtract(cantidad));
    }

    @Transactional
    public void despacharVenta(UUID almacenId, Producto producto, BigDecimal cantidad, UUID greId, Usuario usuario,
            String descripcion) {
        validarAlmacen(almacenId);
        if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La cantidad a despachar debe ser mayor a cero");
        }
        ProductoAlmacen pa = productoAlmacenRepository
                .findByAlmacenIdAndProductoIdForUpdate(almacenId, producto.getId())
                .orElseThrow(() -> new ReglaNegocioException(
                        "No existe stock del producto " + producto.getNombre() + " en el almacén seleccionado"));
        if (!Boolean.TRUE.equals(pa.getAlmacen().getEstado())) {
            throw new ReglaNegocioException("El almacén origen no está activo");
        }
        BigDecimal utilizableLocal = pa.getStockFisico().subtract(pa.getStockRevision());
        if (utilizableLocal.compareTo(cantidad) < 0) {
            throw new ReglaNegocioException(
                    "Stock utilizable local insuficiente en el almacén para: " + producto.getNombre());
        }
        BigDecimal reservadoActual = reservaLocal(producto);
        if (reservadoActual.compareTo(cantidad) < 0) {
            throw new ReglaNegocioException("Reserva de la sucursal insuficiente para despachar: " + producto.getNombre());
        }

        BigDecimal stockInicial = pa.getStockFisico();
        BigDecimal stockResultante = stockInicial.subtract(cantidad);
        pa.setStockFisico(stockResultante);
        productoAlmacenRepository.save(pa);

        guardarReserva(producto, reservadoActual.subtract(cantidad));

        registrarMovimiento(pa, usuario, "SA", "GRE", greId, stockInicial, cantidad, stockResultante, descripcion);
    }

    @Transactional
    public void trasladar(UUID almacenOrigenId, UUID almacenDestinoId, Producto producto, BigDecimal cantidad,
            UUID trasladoId, Usuario usuario, String descripcion) {
        validarAlmacen(almacenOrigenId);
        validarAlmacen(almacenDestinoId);
        if (almacenOrigenId.equals(almacenDestinoId)) {
            throw new ReglaNegocioException("El almacén origen y destino deben ser distintos");
        }
        if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La cantidad a trasladar debe ser mayor a cero");
        }
        ProductoAlmacen origen = productoAlmacenRepository
                .findByAlmacenIdAndProductoIdForUpdate(almacenOrigenId, producto.getId())
                .orElseThrow(() -> new ReglaNegocioException(
                        "Sin existencias en almacén origen para: " + producto.getNombre()));
        if (!Boolean.TRUE.equals(origen.getAlmacen().getEstado())) {
            throw new ReglaNegocioException("El almacén origen no está activo");
        }
        BigDecimal utilizableOrigen = origen.getStockFisico().subtract(origen.getStockRevision());
        if (utilizableOrigen.compareTo(cantidad) < 0) {
            throw new ReglaNegocioException("Stock utilizable insuficiente en origen para: " + producto.getNombre());
        }

        ProductoAlmacen destino = obtenerOCrearProductoAlmacen(almacenDestinoId, producto.getId());
        if (!Boolean.TRUE.equals(destino.getAlmacen().getEstado())) {
            throw new ReglaNegocioException("El almacén destino no está activo");
        }

        BigDecimal iniOrigen = origen.getStockFisico();
        BigDecimal finOrigen = iniOrigen.subtract(cantidad);
        origen.setStockFisico(finOrigen);
        productoAlmacenRepository.save(origen);
        registrarMovimiento(origen, usuario, "SA", "TRASLADO", trasladoId, iniOrigen, cantidad, finOrigen, descripcion);

        BigDecimal iniDestino = destino.getStockFisico();
        BigDecimal finDestino = iniDestino.add(cantidad);
        destino.setStockFisico(finDestino);
        productoAlmacenRepository.save(destino);
        registrarMovimiento(destino, usuario, "EN", "TRASLADO", trasladoId, iniDestino, cantidad, finDestino,
                descripcion);
    }

    @Transactional
    public void recibirDevolucion(UUID almacenId, Producto producto, BigDecimal cantidad, UUID devolucionId,
            Usuario usuario, String descripcion) {
        if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La cantidad devuelta debe ser mayor a cero");
        }
        ProductoAlmacen pa = obtenerOCrearProductoAlmacen(almacenId, producto.getId());
        if (!Boolean.TRUE.equals(pa.getAlmacen().getEstado())) {
            throw new ReglaNegocioException("El almacén receptor no está activo");
        }

        BigDecimal stockInicial = pa.getStockFisico();
        BigDecimal stockResultante = stockInicial.add(cantidad);
        pa.setStockFisico(stockResultante);
        pa.setStockRevision(pa.getStockRevision().add(cantidad));
        productoAlmacenRepository.save(pa);

        registrarMovimiento(pa, usuario, "EN", "DEVOLUCION", devolucionId, stockInicial, cantidad, stockResultante,
                descripcion);
    }

    @Transactional
    public void evaluarDevolucion(UUID almacenId, Producto producto, BigDecimal cantidadApta, BigDecimal cantidadBaja,
            UUID devolucionId, Usuario usuario, String descripcion) {
        validarAlmacen(almacenId);
        BigDecimal total = cantidadApta.add(cantidadBaja);
        ProductoAlmacen pa = productoAlmacenRepository
                .findByAlmacenIdAndProductoIdForUpdate(almacenId, producto.getId())
                .orElseThrow(() -> new ReglaNegocioException("No existe registro en almacén para evaluar devolución"));
        if (pa.getStockRevision().compareTo(total) < 0) {
            throw new ReglaNegocioException("Stock en revisión insuficiente en almacén para evaluar");
        }

        pa.setStockRevision(pa.getStockRevision().subtract(total));
        if (cantidadBaja.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal stockInicial = pa.getStockFisico();
            BigDecimal stockResultante = stockInicial.subtract(cantidadBaja);
            if (stockResultante.compareTo(BigDecimal.ZERO) < 0) {
                throw new ReglaNegocioException("Stock físico insuficiente para dar de baja");
            }
            pa.setStockFisico(stockResultante);
            registrarMovimiento(pa, usuario, "SA", "BAJA_DEVOLUCION", devolucionId, stockInicial, cantidadBaja,
                    stockResultante, descripcion);
        }
        productoAlmacenRepository.save(pa);
    }

    private void registrarMovimiento(ProductoAlmacen pa, Usuario usuario, String tipo, String origenTipo,
            UUID documentoOrigenId,
            BigDecimal stockInicial, BigDecimal cantidad, BigDecimal stockResultante, String descripcion) {
        MovimientoInventario mov = new MovimientoInventario();
        mov.setProductoAlmacen(pa);
        mov.setUsuario(usuario);
        mov.setFechaMovimiento(fechaPeruService.ahora());
        mov.setTipo(tipo);
        mov.setOrigenTipo(origenTipo);
        mov.setDocumentoOrigenId(documentoOrigenId);
        mov.setStockInicial(stockInicial);
        mov.setCantidad(cantidad);
        mov.setStockResultante(stockResultante);
        mov.setDescripcion(descripcion);
        movimientoInventarioRepository.save(mov);
    }

    @Transactional(readOnly = true)
    public List<KardexMovimientoResponse> listarKardex(UUID productoId, UUID almacenId) {
        return convertirListKardexAResponse(movimientoInventarioRepository.findKardexLocal(usuarioActualService.obtenerSucursalId(), productoId, almacenId, null, null, null, null));
    }

    @Transactional(readOnly = true)
    public List<KardexMovimientoResponse> listarKardexFiltrado(
            UUID productoId, UUID almacenId, UUID documentoId, String tipo, LocalDateTime desde, LocalDateTime hasta) {
        String tipoNormalizado = null;
        if (tipo != null && !tipo.isBlank()) {
            tipoNormalizado = tipo.trim().toUpperCase();
            if (!"EN".equals(tipoNormalizado) && !"SA".equals(tipoNormalizado)) {
                throw new ReglaNegocioException("El tipo de movimiento debe ser 'EN' o 'SA'");
            }
        }
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ReglaNegocioException("La fecha 'desde' no puede ser posterior a 'hasta'");
        }
        return convertirListKardexAResponse(
                movimientoInventarioRepository.findKardexLocal(
                        usuarioActualService.obtenerSucursalId(), productoId, almacenId, documentoId, tipoNormalizado, desde, hasta));
    }

    @Transactional(readOnly = true)
    public List<StockAlmacenResponse> obtenerStockPorAlmacen(UUID almacenId) {
        validarAlmacen(almacenId);
        return convertirListStockAResponse(productoAlmacenRepository.findByAlmacenId(almacenId));
    }

    @Transactional(readOnly = true)
    public List<StockAlmacenResponse> obtenerStockPorProducto(UUID productoId) {
        return convertirListStockAResponse(productoAlmacenRepository.findByProductoIdAndAlmacenSucursalId(productoId, usuarioActualService.obtenerSucursalId()));
    }

    public KardexMovimientoResponse convertirKardexAResponse(MovimientoInventario m) {
        String usuarioNombre = null;
        if (m.getUsuario() != null) {
            usuarioNombre = m.getUsuario().getNombre() + " " + m.getUsuario().getApellido();
        }

        return new KardexMovimientoResponse(
                m.getId(),
                m.getProductoAlmacen().getId(),
                m.getProductoAlmacen().getAlmacen().getId(),
                m.getProductoAlmacen().getAlmacen().getCodigo(),
                m.getProductoAlmacen().getProducto().getId(),
                m.getProductoAlmacen().getProducto().getNombre(),
                usuarioNombre,
                m.getFechaMovimiento(),
                m.getTipo(),
                m.getOrigenTipo(),
                m.getDocumentoOrigenId(),
                m.getStockInicial(),
                m.getCantidad(),
                m.getStockResultante(),
                m.getDescripcion());
    }

    public List<KardexMovimientoResponse> convertirListKardexAResponse(List<MovimientoInventario> movimientos) {
        List<KardexMovimientoResponse> responses = new ArrayList<>();
        for (MovimientoInventario m : movimientos) {
            responses.add(convertirKardexAResponse(m));
        }
        return responses;
    }

    public StockAlmacenResponse convertirStockAResponse(ProductoAlmacen pa) {
        return new StockAlmacenResponse(
                pa.getId(),
                pa.getAlmacen().getId(),
                pa.getAlmacen().getCodigo(),
                pa.getProducto().getId(),
                pa.getProducto().getCodigoProducto(),
                pa.getProducto().getNombre(),
                pa.getStockFisico(),
                pa.getStockRevision());
    }

    public List<StockAlmacenResponse> convertirListStockAResponse(List<ProductoAlmacen> lista) {
        List<StockAlmacenResponse> responses = new ArrayList<>();
        for (ProductoAlmacen pa : lista) {
            responses.add(convertirStockAResponse(pa));
        }
        return responses;
    }
}
