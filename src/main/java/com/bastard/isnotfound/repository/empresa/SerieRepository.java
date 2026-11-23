package com.bastard.isnotfound.repository.empresa;

import com.bastard.isnotfound.model.empresa.Serie;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SerieRepository extends JpaRepository<Serie, UUID> {

    Optional<Serie> findBySucursalIdAndTipoDocumentoAndSerie(UUID sucursalId, String tipoDocumento, String serie);

    List<Serie> findBySucursalId(UUID sucursalId);

    List<Serie> findBySucursalIdAndTipoDocumentoAndEstadoTrue(UUID sucursalId, String tipoDocumento);

    boolean existsBySucursalIdAndTipoDocumentoAndSerie(UUID sucursalId, String tipoDocumento, String serie);

    long countBySucursalIdAndEstadoTrue(UUID sucursalId);
}

