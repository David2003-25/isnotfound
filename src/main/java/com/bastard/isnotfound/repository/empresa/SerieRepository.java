package com.bastard.isnotfound.repository.empresa;

import com.bastard.isnotfound.model.empresa.Serie;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SerieRepository extends JpaRepository<Serie, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Serie s WHERE s.id = :id")
    Optional<Serie> findByIdForUpdate(@Param("id") UUID id);

    Optional<Serie> findBySucursalIdAndTipoDocumentoAndSerie(UUID sucursalId, String tipoDocumento, String serie);

    List<Serie> findBySucursalId(UUID sucursalId);

    List<Serie> findBySucursalIdAndTipoDocumentoAndEstadoTrue(UUID sucursalId, String tipoDocumento);

    boolean existsBySucursalIdAndTipoDocumentoAndSerie(UUID sucursalId, String tipoDocumento, String serie);

    boolean existsByTipoDocumentoAndSerie(String tipoDocumento, String serie);

    long countBySucursalIdAndEstadoTrue(UUID sucursalId);
}
