package com.bastard.isnotfound.repository.logistica;

import com.bastard.isnotfound.model.logistica.Traslado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TrasladoRepository extends JpaRepository<Traslado, UUID> {

    java.util.List<Traslado> findBySerieSucursalId(java.util.UUID sucursalId);
    java.util.Optional<Traslado> findByIdAndSerieSucursalId(java.util.UUID id, java.util.UUID sucursalId);
}
