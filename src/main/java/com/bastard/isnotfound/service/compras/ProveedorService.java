package com.bastard.isnotfound.service.compras;

import com.bastard.isnotfound.model.compras.Proveedor;
import com.bastard.isnotfound.repository.compras.ProveedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProveedorService {

    private final ProveedorRepository proveedorRepository;

    public Proveedor registrarProveedor(
        String tipoDocumento,
        String numeroDocumento,
        String razonSocial,
        String nombreComercial,
        String correoElectronico,
        String telefono,
        String pais,
        String direccion,
        String contacto
    ) {
        if (tipoDocumento != null && numeroDocumento != null &&
            proveedorRepository.existsByTipoDocumentoAndNumeroDocumento(tipoDocumento, numeroDocumento)) {
            throw new IllegalArgumentException("Ya existe un proveedor con el documento: " + tipoDocumento + " - " + numeroDocumento);
        }

        Proveedor proveedor = new Proveedor();
        proveedor.setTipoDocumento(tipoDocumento);
        proveedor.setNumeroDocumento(numeroDocumento);
        proveedor.setRazonSocial(razonSocial.trim());
        proveedor.setNombreComercial(nombreComercial);
        proveedor.setCorreoElectronico(correoElectronico);
        proveedor.setTelefono(telefono);
        proveedor.setPais(pais);
        proveedor.setDireccion(direccion);
        proveedor.setContacto(contacto);
        proveedor.setEstado(true);

        return proveedorRepository.save(proveedor);
    }

    public Proveedor actualizarProveedor(
        UUID id,
        String razonSocial,
        String nombreComercial,
        String correoElectronico,
        String telefono,
        String pais,
        String direccion,
        String contacto
    ) {
        Proveedor proveedor = proveedorRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Proveedor no encontrado con ID: " + id));

        if (razonSocial != null) proveedor.setRazonSocial(razonSocial.trim());
        if (nombreComercial != null) proveedor.setNombreComercial(nombreComercial);
        if (correoElectronico != null) proveedor.setCorreoElectronico(correoElectronico);
        if (telefono != null) proveedor.setTelefono(telefono);
        if (pais != null) proveedor.setPais(pais);
        if (direccion != null) proveedor.setDireccion(direccion);
        if (contacto != null) proveedor.setContacto(contacto);

        return proveedorRepository.save(proveedor);
    }

    public void desactivarProveedor(UUID id) {
        Proveedor proveedor = proveedorRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Proveedor no encontrado con ID: " + id));
        proveedor.setEstado(false);
        proveedorRepository.save(proveedor);
    }

    public void reactivarProveedor(UUID id) {
        Proveedor proveedor = proveedorRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Proveedor no encontrado con ID: " + id));
        proveedor.setEstado(true);
        proveedorRepository.save(proveedor);
    }

    public Proveedor obtenerPorId(UUID id) {
        return proveedorRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Proveedor no encontrado con ID: " + id));
    }

    public List<Proveedor> listarTodos() {
        return proveedorRepository.findAll();
    }

    public List<Proveedor> listarPorEstado(Boolean estado) {
        return proveedorRepository.findByEstado(estado);
    }
}

