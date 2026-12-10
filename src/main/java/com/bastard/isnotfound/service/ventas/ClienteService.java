package com.bastard.isnotfound.service.ventas;

import com.bastard.isnotfound.dto.ventas.request.ActualizarClienteRequest;
import com.bastard.isnotfound.dto.ventas.request.CrearClienteRequest;
import com.bastard.isnotfound.dto.ventas.response.ClienteResponse;
import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.RecursoNoEncontradoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.ventas.Cliente;
import com.bastard.isnotfound.repository.ventas.ClienteRepository;
import com.bastard.isnotfound.service.auditoria.AuditoriaService;
import com.bastard.isnotfound.service.comun.IdentificadoresComerciales;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ClienteService {

    private final ClienteRepository clienteRepository;
    private final AuditoriaService auditoriaService;

    @Transactional
    public ClienteResponse registrarCliente(CrearClienteRequest request) {

        String ruc = request.ruc().trim();

        if (clienteRepository.existsByRuc(ruc)) {
            throw new RecursoDuplicadoException(mensajeRucDuplicado(ruc));
        }

        Cliente cliente = new Cliente();

        cliente.setRuc(ruc);
        cliente.setRazonSocial(request.razonSocial().trim());
        cliente.setCorreoElectronico(request.correoElectronico());
        cliente.setTelefono(request.telefono());
        cliente.setUbigeo(request.ubigeo());
        cliente.setDepartamento(request.departamento());
        cliente.setProvincia(request.provincia());
        cliente.setDistrito(request.distrito());
        cliente.setDireccion(request.direccion());
        cliente.setEstado(true);

        Cliente guardado = IdentificadoresComerciales.guardar(
                () -> clienteRepository.saveAndFlush(cliente), mensajeRucDuplicado(ruc));

        auditoriaService.registrarEvento(
                "VENTAS",
                "REGISTRAR",
                "Cliente",
                guardado.getId().toString(),
                "Cliente registrado: " + guardado.getRazonSocial()
        );

        return convertirClienteAResponse(guardado);
    }

    @Transactional
    public ClienteResponse actualizarCliente(
            ActualizarClienteRequest request) {

        Cliente cliente = bloquearCliente(request.id());
        String rucAnterior = cliente.getRuc();
        if (request.ruc() != null) {
            String ruc = request.ruc().trim();
            if (ruc.isBlank() || !ruc.equals(rucAnterior)) {
                IdentificadoresComerciales.validarRuc(ruc);
                if (clienteRepository.tieneDocumentosComerciales(cliente.getId())) {
                    throw new ReglaNegocioException("No se puede modificar el RUC porque el cliente tiene documentos comerciales asociados.");
                }
                if (clienteRepository.existsByRucAndIdNot(ruc, cliente.getId())) {
                    throw new RecursoDuplicadoException(mensajeRucDuplicado(ruc));
                }
                cliente.setRuc(ruc);
            }
        }

        if (request.razonSocial() != null &&
                !request.razonSocial().isBlank()) {

            cliente.setRazonSocial(request.razonSocial().trim());
        }

        if (request.correoElectronico() != null) {
            cliente.setCorreoElectronico(request.correoElectronico());
        }

        if (request.telefono() != null) {
            cliente.setTelefono(request.telefono());
        }

        if (request.ubigeo() != null) {
            cliente.setUbigeo(request.ubigeo());
        }

        if (request.departamento() != null) {
            cliente.setDepartamento(request.departamento());
        }

        if (request.provincia() != null) {
            cliente.setProvincia(request.provincia());
        }

        if (request.distrito() != null) {
            cliente.setDistrito(request.distrito());
        }

        if (request.direccion() != null) {
            cliente.setDireccion(request.direccion());
        }

        Cliente guardado = IdentificadoresComerciales.guardar(
                () -> clienteRepository.saveAndFlush(cliente), mensajeRucDuplicado(cliente.getRuc()));

        auditoriaService.registrarEvento(
                "VENTAS",
                "ACTUALIZAR",
                "Cliente",
                guardado.getId().toString(),
                "Cliente actualizado: " + guardado.getRazonSocial()
                        + IdentificadoresComerciales.detalleCambio("RUC", rucAnterior, guardado.getRuc())
        );

        return convertirClienteAResponse(guardado);
    }

    @Transactional
    public void desactivarCliente(UUID id) {

        Cliente cliente = bloquearCliente(id);

        if (!Boolean.TRUE.equals(cliente.getEstado())) {
            return;
        }

        cliente.setEstado(false);
        clienteRepository.save(cliente);

        auditoriaService.registrarEvento(
                "VENTAS",
                "DESACTIVAR",
                "Cliente",
                id.toString(),
                "Cliente desactivado: " + cliente.getRazonSocial()
        );
    }

    @Transactional
    public void reactivarCliente(UUID id) {

        Cliente cliente = bloquearCliente(id);

        if (Boolean.TRUE.equals(cliente.getEstado())) {
            return;
        }

        cliente.setEstado(true);
        clienteRepository.save(cliente);

        auditoriaService.registrarEvento(
                "VENTAS",
                "REACTIVAR",
                "Cliente",
                id.toString(),
                "Cliente reactivado: " + cliente.getRazonSocial()
        );
    }

    @Transactional(readOnly = true)
    public ClienteResponse obtenerPorId(UUID id) {

        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Cliente no encontrado con ID: " + id));

        return convertirClienteAResponse(cliente);
    }

    @Transactional(readOnly = true)
    public List<ClienteResponse> listarTodos() {

        return convertirListAResponse(
                clienteRepository.findAll());
    }

    @Transactional(readOnly = true)
    public List<ClienteResponse> listarPorEstado(Boolean estado) {

        return convertirListAResponse(
                clienteRepository.findByEstado(estado));
    }

    @Transactional(readOnly = true)
    public List<ClienteResponse> buscarPorRazonSocial(
            String razonSocial) {

        return convertirListAResponse(
                clienteRepository.findByRazonSocialContainingIgnoreCase(
                        razonSocial));
    }

    private Cliente bloquearCliente(UUID id) {
        return clienteRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cliente no encontrado con ID: " + id));
    }

    private String mensajeRucDuplicado(String ruc) {
        return "Ya existe un cliente registrado con el RUC: " + ruc;
    }

    public ClienteResponse convertirClienteAResponse(Cliente cliente) {

        return new ClienteResponse(
                cliente.getId(),
                cliente.getRuc(),
                cliente.getRazonSocial(),
                cliente.getCorreoElectronico(),
                cliente.getTelefono(),
                cliente.getUbigeo(),
                cliente.getDepartamento(),
                cliente.getProvincia(),
                cliente.getDistrito(),
                cliente.getDireccion(),
                cliente.getEstado()
        );
    }

    public List<ClienteResponse> convertirListAResponse(
            List<Cliente> clientes) {

        List<ClienteResponse> responses = new ArrayList<>();

        for (Cliente cliente : clientes) {
            responses.add(convertirClienteAResponse(cliente));
        }

        return responses;
    }
}
