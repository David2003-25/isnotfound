package com.bastard.isnotfound.service.empresa;

import com.bastard.isnotfound.model.empresa.Empresa;
import com.bastard.isnotfound.repository.empresa.EmpresaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EmpresaService {

    private final EmpresaRepository empresaRepository;

    public Optional<Empresa> obtenerConfiguracionPrincipal() {
        List<Empresa> empresas = empresaRepository.findAll();
        return empresas.isEmpty() ? Optional.empty() : Optional.of(empresas.getFirst());
    }

    public Empresa obtenerPorId(UUID id) {
        return empresaRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Empresa no encontrada con ID: " + id));
    }

    public Empresa guardarOActualizar(Empresa empresa) {
        if (empresa.getId() == null && empresaRepository.existsByRuc(empresa.getRuc())) {
            throw new IllegalArgumentException("Ya existe una empresa registrada con el RUC: " + empresa.getRuc());
        }
        return empresaRepository.save(empresa);
    }
}

