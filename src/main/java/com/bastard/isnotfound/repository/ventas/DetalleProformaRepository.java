package com.bastard.isnotfound.repository.ventas;

import com.bastard.isnotfound.model.ventas.DetalleProforma;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DetalleProformaRepository extends JpaRepository<DetalleProforma, UUID> {

    List<DetalleProforma> findByProformaId(UUID proformaId);
}

