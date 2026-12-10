package com.bastard.isnotfound.service.catalogo;

import com.bastard.isnotfound.dto.catalogo.request.ActualizarPresentacionRequest;
import com.bastard.isnotfound.dto.catalogo.request.ActualizarProductoRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearPresentacionRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearProductoRequest;
import com.bastard.isnotfound.dto.catalogo.response.PresentacionResponse;
import com.bastard.isnotfound.dto.catalogo.response.ProductoResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Categoria;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.catalogo.ProductoPresentacion;
import com.bastard.isnotfound.model.catalogo.UnidadMedida;
import com.bastard.isnotfound.repository.catalogo.CategoriaRepository;
import com.bastard.isnotfound.repository.catalogo.ProductoPresentacionRepository;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.catalogo.UnidadMedidaRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.comun.IdentificadoresComerciales;
import com.bastard.isnotfound.repository.ventas.DetalleProformaRepository;
import com.bastard.isnotfound.service.comun.CalculoImportesService;
import com.bastard.isnotfound.service.inventario.InventarioService;
import com.bastard.isnotfound.service.notificaciones.NotificacionService;
import com.bastard.isnotfound.service.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final UnidadMedidaRepository unidadMedidaRepository;
    private final ProductoPresentacionRepository productoPresentacionRepository;
    private final StorageService storageService;
    private final InventarioService inventarioService;
    private final NotificacionService notificacionService;
    private final CalculoImportesService calculoImportesService;
    private final AuditoriaService auditoriaService;
    private final DetalleProformaRepository detalleProformaRepository;

    @Transactional
    public ProductoResponse crearProducto(CrearProductoRequest request) {
        String codigoProducto = IdentificadoresComerciales.normalizarCodigo(request.codigoProducto());
        if (productoRepository.existsByCodigoProducto(codigoProducto)) {
            throw new RecursoDuplicadoException(mensajeCodigoDuplicado(codigoProducto));
        }

        Categoria categoria = categoriaRepository.findById(request.categoriaId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Categoría no encontrada con ID: " + request.categoriaId()));
        if (!Boolean.TRUE.equals(categoria.getEstado())) {
            throw new ReglaNegocioException("La categoría seleccionada está inactiva");
        }

        UnidadMedida unidadMedida = unidadMedidaRepository.findById(request.unidadMedidaId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Unidad de medida no encontrada con ID: " + request.unidadMedidaId()));
        if (!Boolean.TRUE.equals(unidadMedida.getEstado())) {
            throw new ReglaNegocioException("La unidad de medida seleccionada está inactiva");
        }

        calculoImportesService.validarEscala(request.pesoUnitario(), 3, "pesoUnitario");
        calculoImportesService.validarEscala(request.precioUnitarioVenta(), 4, "precioUnitarioVenta");
        if (request.precioUnitarioVenta() != null && request.precioUnitarioVenta().compareTo(BigDecimal.ZERO) < 0) {
            throw new ReglaNegocioException("El precioUnitarioVenta no puede ser negativo");
        }
        calculoImportesService.validarEscala(request.stockMinimo(), 3, "stockMinimo");

        Producto producto = new Producto();
        producto.setCategoria(categoria);
        producto.setUnidadMedida(unidadMedida);
        producto.setNombre(request.nombre().trim());
        producto.setCodigoProducto(codigoProducto);
        producto.setPesoUnitario(request.pesoUnitario());
        producto.setPrecioUnitarioVenta(request.precioUnitarioVenta());
        producto.setTipoAfectacionIgv(request.tipoAfectacionIgv());
        producto.setEstado(true);

        Producto guardado = IdentificadoresComerciales.guardar(
                () -> productoRepository.saveAndFlush(producto), mensajeCodigoDuplicado(codigoProducto));
        inventarioService.configurarMinimo(guardado,
                request.stockMinimo() != null ? request.stockMinimo() : BigDecimal.ZERO);
        auditoriaService.registrarEvento("PRODUCTOS", "CREAR", "Producto", guardado.getId().toString(),
                "Producto creado " + codigoProducto + " (" + guardado.getNombre() + ")");
        notificacionService.notificarCruceStockBajo(
                guardado, false,
                NotificacionService.estaBajo(true, BigDecimal.ZERO, inventarioService.minimoLocal(guardado)),
                BigDecimal.ZERO, inventarioService.minimoLocal(guardado));
        return convertirProductoAResponse(guardado);
    }

    @Transactional
    public ProductoResponse actualizarProducto(ActualizarProductoRequest request) {
        Producto producto = productoRepository.findByIdForUpdate(request.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado con ID: " + request.id()));
        String codigoAnterior = producto.getCodigoProducto();
        if (request.codigoProducto() != null) {
            String codigo = IdentificadoresComerciales.normalizarCodigo(request.codigoProducto());
            if (!codigo.equals(codigoAnterior)) {
                if (productoRepository.existsByCodigoProductoAndIdNot(codigo, producto.getId())) {
                    throw new RecursoDuplicadoException(mensajeCodigoDuplicado(codigo));
                }
                // Una versión anterior puede haber creado proformas sin el nuevo campo.
                detalleProformaRepository.fijarCodigoHistoricoPendiente(producto.getId(), codigoAnterior);
                producto.setCodigoProducto(codigo);
            }
        }

        BigDecimal disponibleActual = inventarioService.calcularStockDisponibleSucursal(producto);
        boolean bajoAntes = NotificacionService.estaBajo(
                Boolean.TRUE.equals(producto.getEstado()), disponibleActual, inventarioService.minimoLocal(producto));

        if (request.categoriaId() != null && !request.categoriaId().equals(producto.getCategoria().getId())) {
            Categoria categoria = categoriaRepository.findById(request.categoriaId())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Categoría no encontrada con ID: " + request.categoriaId()));
            if (!Boolean.TRUE.equals(categoria.getEstado())) {
                throw new ReglaNegocioException("La nueva categoría seleccionada está inactiva");
            }
            producto.setCategoria(categoria);
        }
        if (request.unidadMedidaId() != null && !request.unidadMedidaId().equals(producto.getUnidadMedida().getId())) {
            if (productoRepository.tieneHistoriaOperativa(producto.getId())
                    || inventarioService.tieneFisicoEnEmpresa(producto)
                    || inventarioService.tieneReservaEnEmpresa(producto)) {
                throw new ReglaNegocioException(
                        "No se puede cambiar la unidad base de un producto con existencias, presentaciones o historia operativa");
            }
            UnidadMedida unidadMedida = unidadMedidaRepository.findById(request.unidadMedidaId())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "Unidad de medida no encontrada con ID: " + request.unidadMedidaId()));
            if (!Boolean.TRUE.equals(unidadMedida.getEstado())) {
                throw new ReglaNegocioException("La nueva unidad de medida seleccionada está inactiva");
            }
            producto.setUnidadMedida(unidadMedida);
        }
        if (request.nombre() != null && !request.nombre().isBlank()) {
            producto.setNombre(request.nombre().trim());
        }
        if (request.pesoUnitario() != null) {
            calculoImportesService.validarEscala(request.pesoUnitario(), 3, "pesoUnitario");
            producto.setPesoUnitario(request.pesoUnitario());
        }
        String detallePrecio = "";
        if (request.precioUnitarioVenta() != null) {
            calculoImportesService.validarEscala(request.precioUnitarioVenta(), 4, "precioUnitarioVenta");
            if (request.precioUnitarioVenta().compareTo(BigDecimal.ZERO) < 0) {
                throw new ReglaNegocioException("El precioUnitarioVenta no puede ser negativo");
            }
            detallePrecio = " precio " + producto.getPrecioUnitarioVenta() + " -> " + request.precioUnitarioVenta();
            producto.setPrecioUnitarioVenta(request.precioUnitarioVenta());
        }
        String detalleAfectacion = "";
        if (request.tipoAfectacionIgv() != null
                && request.tipoAfectacionIgv() != producto.getTipoAfectacionIgv()) {

            detalleAfectacion = " afectación IGV "
                    + producto.getTipoAfectacionIgv()
                    + " -> "
                    + request.tipoAfectacionIgv();

            producto.setTipoAfectacionIgv(request.tipoAfectacionIgv());
        }
        if (request.stockMinimo() != null) {
            calculoImportesService.validarEscala(request.stockMinimo(), 3, "stockMinimo");
            inventarioService.configurarMinimo(producto, request.stockMinimo());
        }

        Producto guardado = IdentificadoresComerciales.guardar(
                () -> productoRepository.saveAndFlush(producto), mensajeCodigoDuplicado(producto.getCodigoProducto()));
        boolean bajoDespues = NotificacionService.estaBajo(
                Boolean.TRUE.equals(guardado.getEstado()), disponibleActual, inventarioService.minimoLocal(guardado));
        notificacionService.notificarCruceStockBajo(guardado, bajoAntes, bajoDespues, disponibleActual,
                inventarioService.minimoLocal(guardado));

        auditoriaService.registrarEvento(
                "PRODUCTOS",
                "ACTUALIZAR",
                "Producto",
                guardado.getId().toString(),
                "Producto actualizado "
                        + guardado.getCodigoProducto()
                        + IdentificadoresComerciales.detalleCambio("código", codigoAnterior, guardado.getCodigoProducto())
                        + detallePrecio
                        + detalleAfectacion);
        return convertirProductoAResponse(guardado);
    }

    private String mensajeCodigoDuplicado(String codigo) {
        return "Ya existe un producto con el código: " + codigo;
    }

    @Transactional
    public ProductoResponse subirFotoProducto(UUID id, MultipartFile archivo) {
        Producto producto = productoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado con ID: " + id));

        String fotoAnterior = producto.getFotoUrl();
        String nuevaClave = storageService.guardarArchivo(archivo, "productos");
        producto.setFotoUrl(nuevaClave);
        Producto guardado = productoRepository.save(producto);

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                if (fotoAnterior != null && !fotoAnterior.isBlank() && !fotoAnterior.equals(nuevaClave)) {
                    storageService.eliminarArchivo(fotoAnterior);
                }
            }

            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    storageService.eliminarArchivo(nuevaClave);
                }
            }
        });

        auditoriaService.registrarEvento("PRODUCTOS", "SUBIR_FOTO", "Producto", guardado.getId().toString(),
                "Foto actualizada para producto " + guardado.getCodigoProducto());
        return convertirProductoAResponse(guardado);
    }

    @Transactional
    public void desactivarProducto(UUID id) {
        Producto producto = productoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado con ID: " + id));
        producto.setEstado(false);
        productoRepository.save(producto);
        auditoriaService.registrarEvento("PRODUCTOS", "DESACTIVAR", "Producto", producto.getId().toString(),
                "Producto desactivado " + producto.getCodigoProducto());
    }

    @Transactional
    public void reactivarProducto(UUID id) {
        Producto producto = productoRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado con ID: " + id));
        if (!Boolean.TRUE.equals(producto.getCategoria().getEstado())
                || !Boolean.TRUE.equals(producto.getUnidadMedida().getEstado())) {
            throw new ReglaNegocioException(
                    "No se puede reactivar un producto cuya categoría o unidad de medida está inactiva");
        }
        boolean bajoAntes = false;
        producto.setEstado(true);
        Producto guardado = productoRepository.save(producto);

        BigDecimal disponible = inventarioService.calcularStockDisponibleSucursal(guardado);
        boolean bajoDespues = NotificacionService.estaBajo(true, disponible, inventarioService.minimoLocal(guardado));
        notificacionService.notificarCruceStockBajo(guardado, bajoAntes, bajoDespues, disponible,
                inventarioService.minimoLocal(guardado));

        auditoriaService.registrarEvento("PRODUCTOS", "ACTIVAR", "Producto", guardado.getId().toString(),
                "Producto reactivado " + guardado.getCodigoProducto());
    }

    @Transactional
    public PresentacionResponse agregarPresentacion(CrearPresentacionRequest request) {
        Producto producto = productoRepository.findByIdForUpdate(request.productoId())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Producto no encontrado con ID: " + request.productoId()));
        if (!Boolean.TRUE.equals(producto.getEstado())) {
            throw new ReglaNegocioException("No se pueden agregar presentaciones a un producto inactivo");
        }
        calculoImportesService.validarEscala(request.cantidadPresentacion(), 3, "cantidadPresentacion");

        String nombre = request.nombre().trim();
        if (productoPresentacionRepository.existsByProductoIdAndNombre(request.productoId(), nombre)) {
            throw new RecursoDuplicadoException(
                    "Ya existe una presentación con el nombre: " + nombre + " para este producto");
        }

        ProductoPresentacion presentacion = new ProductoPresentacion();
        presentacion.setProducto(producto);
        presentacion.setNombre(nombre);
        presentacion.setCantidadPresentacion(request.cantidadPresentacion());
        presentacion.setEstado(true);

        ProductoPresentacion guardada = productoPresentacionRepository.save(presentacion);
        auditoriaService.registrarEvento("PRODUCTOS", "CREAR_PRESENTACION", "ProductoPresentacion",
                guardada.getId().toString(),
                "Presentación creada " + nombre + " para " + producto.getCodigoProducto());
        return convertirPresentacionAResponse(guardada);
    }

    @Transactional
    public PresentacionResponse actualizarPresentacion(ActualizarPresentacionRequest request) {
        if ((request.nombre() == null || request.nombre().isBlank()) && request.cantidadPresentacion() == null) {
            throw new ReglaNegocioException("Debe enviar al menos un campo para actualizar la presentación");
        }
        ProductoPresentacion presentacion = productoPresentacionRepository.findById(request.id())
                .orElseThrow(
                        () -> new RecursoNoEncontradoException("Presentación no encontrada con ID: " + request.id()));
        productoRepository.findByIdForUpdate(presentacion.getProducto().getId()).orElseThrow();

        if (request.nombre() != null) {
            if (request.nombre().isBlank()) {
                throw new ReglaNegocioException("El nombre de la presentación no puede estar vacío");
            }
            String nuevoNombre = request.nombre().trim();
            productoPresentacionRepository.findByProductoIdAndNombre(presentacion.getProducto().getId(), nuevoNombre)
                    .filter(otra -> !otra.getId().equals(presentacion.getId()))
                    .ifPresent(otra -> {
                        throw new RecursoDuplicadoException(
                                "Ya existe otra presentación con el nombre: " + nuevoNombre);
                    });
            presentacion.setNombre(nuevoNombre);
        }
        if (request.cantidadPresentacion() != null) {
            calculoImportesService.validarEscala(request.cantidadPresentacion(), 3, "cantidadPresentacion");
            presentacion.setCantidadPresentacion(request.cantidadPresentacion());
        }

        ProductoPresentacion guardada = productoPresentacionRepository.save(presentacion);
        auditoriaService.registrarEvento("PRODUCTOS", "ACTUALIZAR_PRESENTACION", "ProductoPresentacion",
                guardada.getId().toString(),
                "Presentación actualizada " + guardada.getNombre());
        return convertirPresentacionAResponse(guardada);
    }

    @Transactional
    public void desactivarPresentacion(UUID presentacionId) {
        ProductoPresentacion presentacion = productoPresentacionRepository.findById(presentacionId)
                .orElseThrow(
                        () -> new RecursoNoEncontradoException("Presentación no encontrada con ID: " + presentacionId));
        productoRepository.findByIdForUpdate(presentacion.getProducto().getId()).orElseThrow();
        presentacion.setEstado(false);
        productoPresentacionRepository.save(presentacion);
        auditoriaService.registrarEvento("PRODUCTOS", "DESACTIVAR_PRESENTACION", "ProductoPresentacion",
                presentacion.getId().toString(),
                "Presentación desactivada " + presentacion.getNombre());
    }

    @Transactional
    public void reactivarPresentacion(UUID presentacionId) {
        ProductoPresentacion presentacion = productoPresentacionRepository.findById(presentacionId)
                .orElseThrow(
                        () -> new RecursoNoEncontradoException("Presentación no encontrada con ID: " + presentacionId));
        Producto producto = productoRepository.findByIdForUpdate(presentacion.getProducto().getId()).orElseThrow();
        if (!Boolean.TRUE.equals(producto.getEstado())) {
            throw new ReglaNegocioException("No se puede reactivar una presentación de un producto inactivo");
        }
        presentacion.setEstado(true);
        productoPresentacionRepository.save(presentacion);
        auditoriaService.registrarEvento("PRODUCTOS", "ACTIVAR_PRESENTACION", "ProductoPresentacion",
                presentacion.getId().toString(),
                "Presentación reactivada " + presentacion.getNombre());
    }

    @Transactional(readOnly = true)
    public List<PresentacionResponse> listarPresentaciones(UUID productoId, boolean soloActivas) {
        List<ProductoPresentacion> presentaciones = soloActivas
                ? productoPresentacionRepository.findByProductoIdAndEstadoTrue(productoId)
                : productoPresentacionRepository.findByProductoId(productoId);
        return convertirListPresentacionesAResponse(presentaciones);
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtenerPorId(UUID id) {
        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado con ID: " + id));
        return convertirProductoAResponse(producto);
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtenerPorCodigo(String codigo) {
        Producto producto = productoRepository.findByCodigoProducto(codigo.trim().toUpperCase())
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado con código: " + codigo));
        return convertirProductoAResponse(producto);
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarTodos() {
        return convertirListProductosAResponse(productoRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarPorCategoria(Integer categoriaId) {
        return convertirListProductosAResponse(productoRepository.findByCategoriaId(categoriaId));
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarPorEstado(Boolean estado) {
        return convertirListProductosAResponse(productoRepository.findByEstado(estado));
    }

    @Transactional(readOnly = true)
    public List<ProductoResponse> listarProductosConBajoStock() {
        return convertirListProductosAResponse(productoRepository.findByEstado(true)).stream()
                .filter(p -> p.stockDisponible().compareTo(p.stockMinimo()) <= 0).toList();
    }

    private boolean puedeVerPrecioVenta() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return true;
        }
        boolean soloAlmacen = auth.getAuthorities().stream().anyMatch(a -> "ALMACENES".equals(a.getAuthority()))
                && auth.getAuthorities().stream().noneMatch(a -> "PRODUCTOS".equals(a.getAuthority())
                        || "VENTAS".equals(a.getAuthority()) || "COMPRAS".equals(a.getAuthority()));
        return !soloAlmacen;
    }

    public ProductoResponse convertirProductoAResponse(Producto producto) {
        BigDecimal fisico = inventarioService.calcularStockFisicoSucursal(producto.getId());
        BigDecimal reservado = inventarioService.reservaLocal(producto);
        BigDecimal revision = inventarioService.calcularStockRevisionSucursal(producto.getId());
        BigDecimal disponible = fisico.subtract(reservado).subtract(revision);
        boolean verPrecio = puedeVerPrecioVenta();

        return new ProductoResponse(
                producto.getId(),
                producto.getCategoria().getId(),
                producto.getCategoria().getNombre(),
                producto.getUnidadMedida().getId(),
                producto.getUnidadMedida().getNombre(),
                producto.getCodigoProducto(),
                producto.getNombre(),
                producto.getPesoUnitario(),
                verPrecio ? producto.getPrecioUnitarioVenta() : null,
                producto.getTipoAfectacionIgv(),
                inventarioService.minimoLocal(producto),
                fisico,
                reservado,
                revision,
                disponible,
                storageService.urlPublica(producto.getFotoUrl()),
                producto.getEstado());
    }

    public List<ProductoResponse> convertirListProductosAResponse(List<Producto> productos) {
        var mapaStocks = inventarioService.consultarStocksSucursal(productos);
        boolean verPrecio = puedeVerPrecioVenta();
        List<ProductoResponse> responses = new ArrayList<>();
        for (Producto p : productos) {
            var stock = mapaStocks.get(p.getId());
            BigDecimal fisico = stock != null ? stock.fisico() : BigDecimal.ZERO;
            BigDecimal reservado = stock != null ? stock.reservado() : BigDecimal.ZERO;
            BigDecimal revision = stock != null ? stock.revision() : BigDecimal.ZERO;
            BigDecimal disponible = stock != null ? stock.disponible() : BigDecimal.ZERO;
            responses.add(new ProductoResponse(
                    p.getId(),
                    p.getCategoria().getId(),
                    p.getCategoria().getNombre(),
                    p.getUnidadMedida().getId(),
                    p.getUnidadMedida().getNombre(),
                    p.getCodigoProducto(),
                    p.getNombre(),
                    p.getPesoUnitario(),
                    verPrecio ? p.getPrecioUnitarioVenta() : null,
                    p.getTipoAfectacionIgv(),
                    stock != null ? stock.minimo() : BigDecimal.ZERO,
                    fisico,
                    reservado,
                    revision,
                    disponible,
                    storageService.urlPublica(p.getFotoUrl()),
                    p.getEstado()));
        }
        return responses;
    }

    public PresentacionResponse convertirPresentacionAResponse(ProductoPresentacion presentacion) {
        return new PresentacionResponse(
                presentacion.getId(),
                presentacion.getProducto().getId(),
                presentacion.getNombre(),
                presentacion.getCantidadPresentacion(),
                presentacion.getEstado());
    }

    public List<PresentacionResponse> convertirListPresentacionesAResponse(List<ProductoPresentacion> presentaciones) {
        List<PresentacionResponse> responses = new ArrayList<>();
        for (ProductoPresentacion pp : presentaciones) {
            responses.add(convertirPresentacionAResponse(pp));
        }
        return responses;
    }
}
