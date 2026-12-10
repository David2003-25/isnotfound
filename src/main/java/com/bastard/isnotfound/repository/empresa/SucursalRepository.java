package com.bastard.isnotfound.repository.empresa;

import com.bastard.isnotfound.model.empresa.Sucursal;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SucursalRepository extends JpaRepository<Sucursal, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Sucursal s WHERE s.id = :id")
    Optional<Sucursal> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Sucursal s WHERE s.id = :id AND s.empresa.id = :empresaId")
    Optional<Sucursal> findByIdAndEmpresaIdForUpdate(@Param("id") UUID id, @Param("empresaId") UUID empresaId);

    Optional<Sucursal> findByIdAndEmpresaId(UUID id, UUID empresaId);

    List<Sucursal> findByEmpresaId(UUID empresaId);

    Optional<Sucursal> findByEmpresaIdAndCodigoEstablecimiento(UUID empresaId, String codigoEstablecimiento);

    List<Sucursal> findByEmpresaIdAndEstado(UUID empresaId, Boolean estado);

    boolean existsByEmpresaIdAndCodigoEstablecimiento(UUID empresaId, String codigoEstablecimiento);

    boolean existsByEmpresaIdAndCodigoEstablecimientoAndIdNot(UUID empresaId, String codigoEstablecimiento, UUID id);
}
