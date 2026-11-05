package com.bastard.isnotfound.repository.ventas;

import com.bastard.isnotfound.model.ventas.DetalleProforma;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DetalleProformaRepository extends JpaRepository<DetalleProforma, UUID> {

    List<DetalleProforma> findByProformaId(UUID proformaId);
}

