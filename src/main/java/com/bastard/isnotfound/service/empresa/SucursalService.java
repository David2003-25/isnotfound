package com.bastard.isnotfound.service.empresa;

import com.bastard.isnotfound.model.empresa.Empresa;
import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import com.bastard.isnotfound.repository.empresa.SerieRepository;
import com.bastard.isnotfound.repository.empresa.SucursalRepository;
import com.bastard.isnotfound.repository.inventario.AlmacenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SucursalService {

    private final SucursalRepository sucursalRepository;
    private final EmpresaRepository empresaRepository;
    private final AlmacenRepository almacenRepository;
    private final SerieRepository serieRepository;

    public Sucursal registrarSucursal(
        UUID empresaId,
        String codigoEstablecimiento,
        String nombre,
        String direccion,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        String telefono,
        String email
    ) {
        if (sucursalRepository.existsByEmpresaIdAndCodigoEstablecimiento(empresaId, codigoEstablecimiento)) {
            throw new IllegalArgumentException("Ya existe una sucursal con el código de establecimiento: " + codigoEstablecimiento);
        }

        Empresa empresa = empresaRepository.findById(empresaId)
            .orElseThrow(() -> new IllegalArgumentException("Empresa no encontrada con ID: " + empresaId));

        Sucursal sucursal = new Sucursal();
        sucursal.setEmpresa(empresa);
        sucursal.setCodigoEstablecimiento(codigoEstablecimiento);
        sucursal.setNombre(nombre);
        sucursal.setDireccion(direccion);
        sucursal.setUbigeo(ubigeo);
        sucursal.setDepartamento(departamento);
        sucursal.setProvincia(provincia);
        sucursal.setDistrito(distrito);
        sucursal.setTelefono(telefono);
        sucursal.setEmail(email);
        sucursal.setEstado(true);

        return sucursalRepository.save(sucursal);
    }

    public Sucursal actualizarSucursal(
        UUID id,
        String nombre,
        String direccion,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        String telefono,
        String email
    ) {
        Sucursal sucursal = sucursalRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Sucursal no encontrada con ID: " + id));

        if (nombre != null) sucursal.setNombre(nombre);
        if (direccion != null) sucursal.setDireccion(direccion);
        if (ubigeo != null) sucursal.setUbigeo(ubigeo);
        if (departamento != null) sucursal.setDepartamento(departamento);
        if (provincia != null) sucursal.setProvincia(provincia);
        if (distrito != null) sucursal.setDistrito(distrito);
        if (telefono != null) sucursal.setTelefono(telefono);
        if (email != null) sucursal.setEmail(email);

        return sucursalRepository.save(sucursal);
    }

    public void desactivarSucursal(UUID id) {
        Sucursal sucursal = sucursalRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Sucursal no encontrada con ID: " + id));

        // RN015: No se podrá desactivar una sucursal que tenga almacenes activos o series en uso
        long almacenesActivos = almacenRepository.countBySucursalIdAndEstadoTrue(id);
        if (almacenesActivos > 0) {
            throw new IllegalStateException("No se puede desactivar la sucursal porque tiene " + almacenesActivos + " almacén(es) activo(s).");
        }

        long seriesActivas = serieRepository.countBySucursalIdAndEstadoTrue(id);
        if (seriesActivas > 0) {
            throw new IllegalStateException("No se puede desactivar la sucursal porque tiene " + seriesActivas + " serie(s) de comprobantes activa(s).");
        }

        sucursal.setEstado(false);
        sucursalRepository.save(sucursal);
    }

    public void reactivarSucursal(UUID id) {
        Sucursal sucursal = sucursalRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Sucursal no encontrada con ID: " + id));
        sucursal.setEstado(true);
        sucursalRepository.save(sucursal);
    }

    public Sucursal obtenerPorId(UUID id) {
        return sucursalRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Sucursal no encontrada con ID: " + id));
    }

    public List<Sucursal> listarPorEmpresa(UUID empresaId) {
        return sucursalRepository.findByEmpresaId(empresaId);
    }

    public List<Sucursal> listarPorEstado(Boolean estado) {
        return sucursalRepository.findByEstado(estado);
    }

    public List<Sucursal> listarTodas() {
        return sucursalRepository.findAll();
    }
}

