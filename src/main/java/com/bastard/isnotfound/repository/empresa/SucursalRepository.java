package com.bastard.isnotfound.repository.empresa;

import com.bastard.isnotfound.model.empresa.Sucursal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SucursalRepository extends JpaRepository<Sucursal, UUID> {

    List<Sucursal> findByEmpresaId(UUID empresaId);

    Optional<Sucursal> findByEmpresaIdAndCodigoEstablecimiento(UUID empresaId, String codigoEstablecimiento);

    List<Sucursal> findByEstado(Boolean estado);

    boolean existsByEmpresaIdAndCodigoEstablecimiento(UUID empresaId, String codigoEstablecimiento);
}

