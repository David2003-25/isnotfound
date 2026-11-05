package com.bastard.isnotfound.repository.seguridad;

import com.bastard.isnotfound.model.seguridad.Sesion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SesionRepository extends JpaRepository<Sesion, UUID> {

    Optional<Sesion> findByTokenAndEstadoTrue(byte[] token);

    List<Sesion> findByUsuarioIdAndEstadoTrue(UUID usuarioId);

    long countByUsuarioIdAndEstadoTrue(UUID usuarioId);
}

