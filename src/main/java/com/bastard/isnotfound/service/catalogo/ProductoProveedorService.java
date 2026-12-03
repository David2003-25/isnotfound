package com.bastard.isnotfound.service.catalogo;

import com.bastard.isnotfound.dto.catalogo.request.ActualizarCondicionesProveedorRequest;
import com.bastard.isnotfound.dto.catalogo.request.AsociarProductoProveedorRequest;
import com.bastard.isnotfound.dto.catalogo.response.ProductoProveedorResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.catalogo.Producto;
import com.bastard.isnotfound.model.catalogo.ProductoProveedor;
import com.bastard.isnotfound.model.compras.Proveedor;
import com.bastard.isnotfound.repository.catalogo.ProductoProveedorRepository;
import com.bastard.isnotfound.repository.catalogo.ProductoRepository;
import com.bastard.isnotfound.repository.compras.ProveedorRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductoProveedorService {

    private final ProductoProveedorRepository productoProveedorRepository;
    private final ProductoRepository productoRepository;
    private final ProveedorRepository proveedorRepository;
    private final AuditoriaService auditoriaService;

    @Transactional
    public ProductoProveedorResponse asociarProductoProveedor(AsociarProductoProveedorRequest request) {
        if (productoProveedorRepository.existsByProductoIdAndProveedorId(request.productoId(), request.proveedorId())) {
            throw new RecursoDuplicadoException("El producto ya se encuentra asociado a este proveedor");
        }

        Producto producto = productoRepository.findById(request.productoId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto no encontrado con ID: " + request.productoId()));
        if (!Boolean.TRUE.equals(producto.getEstado())) {
            throw new ReglaNegocioException("El producto debe estar activo para asociarse a un proveedor");
        }

        Proveedor proveedor = proveedorRepository.findById(request.proveedorId())
                .orElseThrow(() -> new RecursoNoEncontradoException("Proveedor no encontrado con ID: " + request.proveedorId()));
        if (!Boolean.TRUE.equals(proveedor.getEstado())) {
            throw new ReglaNegocioException("El proveedor debe estar activo para asociarse a un producto");
        }

        ProductoProveedor asociacion = new ProductoProveedor();
        asociacion.setProducto(producto);
        asociacion.setProveedor(proveedor);
        asociacion.setCodigoProveedor(request.codigoProveedor());
        asociacion.setPrecioReferencial(request.precioReferencial());
        asociacion.setMoneda(request.moneda() != null ? request.moneda().toUpperCase().trim() : "PEN");
        asociacion.setEstado(true);

        ProductoProveedor guardada = productoProveedorRepository.save(asociacion);
        auditoriaService.registrarEvento("PRODUCTOS", "ASOCIAR_PROVEEDOR", "ProductoProveedor", guardada.getId().toString(),
                "Asociación creada producto " + producto.getCodigoProducto() + " con proveedor " + proveedor.getRazonSocial());
        return convertirProductoProveedorAResponse(guardada);
    }

    @Transactional
    public ProductoProveedorResponse actualizarCondiciones(ActualizarCondicionesProveedorRequest request) {
        ProductoProveedor asociacion = productoProveedorRepository.findById(request.id())
                .orElseThrow(() -> new RecursoNoEncontradoException("Asociación Producto-Proveedor no encontrada con ID: " + request.id()));

        if (request.codigoProveedor() != null) {
            asociacion.setCodigoProveedor(request.codigoProveedor());
        }
        if (request.precioReferencial() != null) {
            asociacion.setPrecioReferencial(request.precioReferencial());
        }
        if (request.moneda() != null && !request.moneda().isBlank()) {
            asociacion.setMoneda(request.moneda().toUpperCase().trim());
        }

        ProductoProveedor guardada = productoProveedorRepository.save(asociacion);
        auditoriaService.registrarEvento("PRODUCTOS", "ACTUALIZAR_PROVEEDOR", "ProductoProveedor", guardada.getId().toString(),
                "Condiciones actualizadas para asociación " + guardada.getId());
        return convertirProductoProveedorAResponse(guardada);
    }

    @Transactional
    public void desactivarAsociacion(UUID id) {
        ProductoProveedor asociacion = productoProveedorRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Asociación Producto-Proveedor no encontrada con ID: " + id));
        asociacion.setEstado(false);
        productoProveedorRepository.save(asociacion);
        auditoriaService.registrarEvento("PRODUCTOS", "DESACTIVAR_PROVEEDOR", "ProductoProveedor", id.toString(),
                "Asociación desactivada");
    }

    @Transactional
    public void reactivarAsociacion(UUID id) {
        ProductoProveedor asociacion = productoProveedorRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Asociación Producto-Proveedor no encontrada con ID: " + id));
        if (!Boolean.TRUE.equals(asociacion.getProducto().getEstado()) || !Boolean.TRUE.equals(asociacion.getProveedor().getEstado())) {
            throw new ReglaNegocioException("El producto y el proveedor deben estar activos para reactivar la asociación");
        }
        asociacion.setEstado(true);
        productoProveedorRepository.save(asociacion);
        auditoriaService.registrarEvento("PRODUCTOS", "REACTIVAR_PROVEEDOR", "ProductoProveedor", id.toString(),
                "Asociación reactivada");
    }

    @Transactional(readOnly = true)
    public List<ProductoProveedorResponse> listarPorProducto(UUID productoId) {
        return convertirListAResponse(productoProveedorRepository.findByProductoId(productoId));
    }

    @Transactional(readOnly = true)
    public List<ProductoProveedorResponse> listarPorProveedor(UUID proveedorId) {
        return convertirListAResponse(productoProveedorRepository.findByProveedorId(proveedorId));
    }

    public ProductoProveedorResponse convertirProductoProveedorAResponse(ProductoProveedor asociacion) {
        return new ProductoProveedorResponse(
                asociacion.getId(),
                asociacion.getProducto().getId(),
                asociacion.getProducto().getNombre(),
                asociacion.getProducto().getCodigoProducto(),
                asociacion.getProveedor().getId(),
                asociacion.getProveedor().getRazonSocial(),
                asociacion.getCodigoProveedor(),
                asociacion.getPrecioReferencial(),
                asociacion.getMoneda(),
                asociacion.getEstado()
        );
    }

    public List<ProductoProveedorResponse> convertirListAResponse(List<ProductoProveedor> asociaciones) {
        List<ProductoProveedorResponse> responses = new ArrayList<>();
        for (ProductoProveedor pp : asociaciones) {
            responses.add(convertirProductoProveedorAResponse(pp));
        }
        return responses;
    }
}
