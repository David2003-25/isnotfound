package com.bastard.isnotfound.repository.ventas;

import com.bastard.isnotfound.model.ventas.Proforma;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface ProformaRepository extends JpaRepository<Proforma, UUID> {

    List<Proforma> findByClienteId(UUID clienteId);

    List<Proforma> findByUsuarioId(UUID usuarioId);

    List<Proforma> findByEstado(String estado);

    List<Proforma> findByFechaProformaBetween(LocalDate inicio, LocalDate fin);
}

