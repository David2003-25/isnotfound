package com.bastard.isnotfound.repository.inventario;

import com.bastard.isnotfound.model.inventario.Almacen;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AlmacenRepository extends JpaRepository<Almacen, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Almacen a WHERE a.id = :id")
    Optional<Almacen> findByIdForUpdate(@Param("id") UUID id);

    // Consulta escalar: identifica la sucursal sin cargar el almacén antes de bloquearlo.
    @Query("SELECT a.sucursal.id FROM Almacen a WHERE a.id = :id")
    Optional<UUID> findSucursalIdByAlmacenId(@Param("id") UUID id);

    List<Almacen> findBySucursalId(UUID sucursalId);

    Optional<Almacen> findBySucursalIdAndCodigo(UUID sucursalId, String codigo);

    boolean existsBySucursalIdAndCodigo(UUID sucursalId, String codigo);

    List<Almacen> findByEstado(Boolean estado);

    long countBySucursalIdAndEstadoTrue(UUID sucursalId);
}

