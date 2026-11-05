package com.bastard.isnotfound.service.inventario;

import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.inventario.Almacen;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import com.bastard.isnotfound.repository.seguridad.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AlmacenService {

    private final AlmacenRepository almacenRepository;
    private final SucursalRepository sucursalRepository;
    private final UsuarioRepository usuarioRepository;

    public Almacen registrarAlmacen(
        UUID sucursalId,
        UUID responsableId,
        String codigo,
        String ubicacion,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito
    ) {
        if (almacenRepository.existsBySucursalIdAndCodigo(sucursalId, codigo)) {
            throw new IllegalArgumentException("Ya existe un almacén con el código: " + codigo + " en esta sucursal.");
        }

        Sucursal sucursal = sucursalRepository.findById(sucursalId)
            .orElseThrow(() -> new IllegalArgumentException("Sucursal no encontrada con ID: " + sucursalId));

        Usuario responsable = null;
        if (responsableId != null) {
            responsable = usuarioRepository.findById(responsableId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario responsable no encontrado con ID: " + responsableId));
        }

        Almacen almacen = new Almacen();
        almacen.setSucursal(sucursal);
        almacen.setResponsable(responsable);
        almacen.setCodigo(codigo.trim().toUpperCase());
        almacen.setUbicacion(ubicacion);
        almacen.setUbigeo(ubigeo);
        almacen.setDepartamento(departamento);
        almacen.setProvincia(provincia);
        almacen.setDistrito(distrito);
        almacen.setEstado(true);

        return almacenRepository.save(almacen);
    }

    public Almacen actualizarAlmacen(
        UUID id,
        UUID responsableId,
        String ubicacion,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito
    ) {
        Almacen almacen = almacenRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Almacén no encontrado con ID: " + id));

        if (responsableId != null) {
            Usuario responsable = usuarioRepository.findById(responsableId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario responsable no encontrado con ID: " + responsableId));
            almacen.setResponsable(responsable);
        }
        if (ubicacion != null) almacen.setUbicacion(ubicacion);
        if (ubigeo != null) almacen.setUbigeo(ubigeo);
        if (departamento != null) almacen.setDepartamento(departamento);
        if (provincia != null) almacen.setProvincia(provincia);
        if (distrito != null) almacen.setDistrito(distrito);

        return almacenRepository.save(almacen);
    }

    public void desactivarAlmacen(UUID id) {
        Almacen almacen = almacenRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Almacén no encontrado con ID: " + id));
        almacen.setEstado(false);
        almacenRepository.save(almacen);
    }

    public void reactivarAlmacen(UUID id) {
        Almacen almacen = almacenRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Almacén no encontrado con ID: " + id));
        almacen.setEstado(true);
        almacenRepository.save(almacen);
    }

    public Almacen obtenerPorId(UUID id) {
        return almacenRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Almacén no encontrado con ID: " + id));
    }

    public List<Almacen> listarPorSucursal(UUID sucursalId) {
        return almacenRepository.findBySucursalId(sucursalId);
    }

    public List<Almacen> listarPorEstado(Boolean estado) {
        return almacenRepository.findByEstado(estado);
    }

    public List<Almacen> listarTodos() {
        return almacenRepository.findAll();
    }
}

