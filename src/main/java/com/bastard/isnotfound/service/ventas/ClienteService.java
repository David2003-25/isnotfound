package com.bastard.isnotfound.service.ventas;

import com.bastard.isnotfound.model.ventas.Cliente;
import com.bastard.isnotfound.repository.ventas.ClienteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ClienteService {

    private final ClienteRepository clienteRepository;

    public Cliente registrarCliente(
        String ruc,
        String razonSocial,
        String correoElectronico,
        String telefono,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        String direccion
    ) {
        if (clienteRepository.existsByRuc(ruc)) {
            throw new IllegalArgumentException("Ya existe un cliente registrado con el RUC: " + ruc);
        }

        Cliente cliente = new Cliente();
        cliente.setRuc(ruc.trim());
        cliente.setRazonSocial(razonSocial.trim());
        cliente.setCorreoElectronico(correoElectronico);
        cliente.setTelefono(telefono);
        cliente.setUbigeo(ubigeo);
        cliente.setDepartamento(departamento);
        cliente.setProvincia(provincia);
        cliente.setDistrito(distrito);
        cliente.setDireccion(direccion);
        cliente.setEstado(true);

        return clienteRepository.save(cliente);
    }

    public Cliente actualizarCliente(
        UUID id,
        String razonSocial,
        String correoElectronico,
        String telefono,
        String ubigeo,
        String departamento,
        String provincia,
        String distrito,
        String direccion
    ) {
        Cliente cliente = clienteRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Cliente no encontrado con ID: " + id));

        if (razonSocial != null) cliente.setRazonSocial(razonSocial.trim());
        if (correoElectronico != null) cliente.setCorreoElectronico(correoElectronico);
        if (telefono != null) cliente.setTelefono(telefono);
        if (ubigeo != null) cliente.setUbigeo(ubigeo);
        if (departamento != null) cliente.setDepartamento(departamento);
        if (provincia != null) cliente.setProvincia(provincia);
        if (distrito != null) cliente.setDistrito(distrito);
        if (direccion != null) cliente.setDireccion(direccion);

        return clienteRepository.save(cliente);
    }

    public void desactivarCliente(UUID id) {
        Cliente cliente = clienteRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Cliente no encontrado con ID: " + id));
        cliente.setEstado(false);
        clienteRepository.save(cliente);
    }

    public void reactivarCliente(UUID id) {
        Cliente cliente = clienteRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Cliente no encontrado con ID: " + id));
        cliente.setEstado(true);
        clienteRepository.save(cliente);
    }

    public Cliente obtenerPorId(UUID id) {
        return clienteRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Cliente no encontrado con ID: " + id));
    }

    public List<Cliente> listarTodos() {
        return clienteRepository.findAll();
    }

    public List<Cliente> listarPorEstado(Boolean estado) {
        return clienteRepository.findByEstado(estado);
    }

    public List<Cliente> buscarPorRazonSocial(String razonSocial) {
        return clienteRepository.findByRazonSocialContainingIgnoreCase(razonSocial);
    }
}

