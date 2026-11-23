package com.bastard.isnotfound.repository.ventas;

import com.bastard.isnotfound.model.ventas.Proforma;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ProformaRepository extends JpaRepository<Proforma, UUID> {

    List<Proforma> findByClienteId(UUID clienteId);

    List<Proforma> findByUsuarioId(UUID usuarioId);

    List<Proforma> findByEstado(String estado);

    List<Proforma> findByFechaProformaBetween(LocalDate inicio, LocalDate fin);
}

