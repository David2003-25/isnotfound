package com.bastard.isnotfound.repository.seguridad;

import com.bastard.isnotfound.model.seguridad.Permiso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PermisoRepository extends JpaRepository<Permiso, UUID> {

    Optional<Permiso> findByNombre(String nombre);

    boolean existsByNombre(String nombre);
}

