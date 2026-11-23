package com.bastard.isnotfound.repository.seguridad;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bastard.isnotfound.model.seguridad.Modulo;

public interface ModuloRepository extends JpaRepository<Modulo, UUID> {
    Optional<Modulo> findByCodigo(String codigo);
}
