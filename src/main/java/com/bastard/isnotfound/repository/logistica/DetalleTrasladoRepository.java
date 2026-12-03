package com.bastard.isnotfound.repository.logistica;

import com.bastard.isnotfound.model.logistica.DetalleTraslado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DetalleTrasladoRepository extends JpaRepository<DetalleTraslado, UUID> {
    List<DetalleTraslado> findByTrasladoId(UUID trasladoId);
}
