package com.bastard.isnotfound.repository.inventario;

import com.bastard.isnotfound.model.inventario.Almacen;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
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

    @Query("SELECT a.sucursal.id FROM Almacen a WHERE a.id = :id AND a.sucursal.empresa.id = :empresaId")
    Optional<UUID> findSucursalIdByAlmacenIdAndEmpresaId(@Param("id") UUID id, @Param("empresaId") UUID empresaId);

    @Modifying
    @Query("UPDATE Almacen a SET a.responsable = null WHERE a.sucursal.id = :sucursalId AND a.responsable.id = :usuarioId")
    void desvincularResponsableDeSucursal(@Param("usuarioId") UUID usuarioId, @Param("sucursalId") UUID sucursalId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Almacen a WHERE a.id = :id AND a.sucursal.empresa.id = :empresaId")
    Optional<Almacen> findByIdAndSucursalEmpresaIdForUpdate(@Param("id") UUID id, @Param("empresaId") UUID empresaId);

    Optional<Almacen> findByIdAndSucursalEmpresaId(UUID id, UUID empresaId);

    @EntityGraph(attributePaths = {"sucursal", "responsable"})
    List<Almacen> findBySucursalEmpresaId(UUID empresaId);

    @EntityGraph(attributePaths = {"sucursal", "responsable"})
    List<Almacen> findBySucursalId(UUID sucursalId);

    Optional<Almacen> findBySucursalIdAndCodigo(UUID sucursalId, String codigo);

    boolean existsBySucursalIdAndCodigo(UUID sucursalId, String codigo);

    boolean existsBySucursalIdAndCodigoAndIdNot(UUID sucursalId, String codigo, UUID id);

    List<Almacen> findBySucursalIdAndEstado(UUID sucursalId, Boolean estado);

    long countBySucursalIdAndEstadoTrue(UUID sucursalId);
}
