package com.bastard.isnotfound.repository.seguridad;

import com.bastard.isnotfound.model.seguridad.Sesion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;


public interface SesionRepository extends JpaRepository<Sesion, UUID> {

    Optional<Sesion> findByJti(String jti);
}

