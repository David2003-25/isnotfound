package com.bastard.isnotfound.repository.inventario;

import com.bastard.isnotfound.model.inventario.Almacen;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AlmacenRepository extends JpaRepository<Almacen, UUID> {

    List<Almacen> findBySucursalId(UUID sucursalId);

    Optional<Almacen> findBySucursalIdAndCodigo(UUID sucursalId, String codigo);

    boolean existsBySucursalIdAndCodigo(UUID sucursalId, String codigo);

    List<Almacen> findByEstado(Boolean estado);

    long countBySucursalIdAndEstadoTrue(UUID sucursalId);
}

