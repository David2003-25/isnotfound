package com.bastard.isnotfound.repository.ventas;

import com.bastard.isnotfound.model.ventas.Cliente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClienteRepository extends JpaRepository<Cliente, UUID> {

    Optional<Cliente> findByRuc(String ruc);

    boolean existsByRuc(String ruc);

    List<Cliente> findByEstado(Boolean estado);

    List<Cliente> findByRazonSocialContainingIgnoreCase(String razonSocial);
}

