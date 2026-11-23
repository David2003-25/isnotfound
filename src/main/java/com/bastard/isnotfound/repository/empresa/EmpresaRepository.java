package com.bastard.isnotfound.repository.empresa;

import com.bastard.isnotfound.model.empresa.Empresa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EmpresaRepository extends JpaRepository<Empresa, UUID> {

    Optional<Empresa> findByRuc(String ruc);

    boolean existsByRuc(String ruc);
}

