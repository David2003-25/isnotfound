package com.bastard.isnotfound.repository.catalogo;

import com.bastard.isnotfound.model.catalogo.UnidadMedida;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UnidadMedidaRepository extends JpaRepository<UnidadMedida, Integer> {

    Optional<UnidadMedida> findByCodigo(String codigo);

    boolean existsByCodigo(String codigo);

    List<UnidadMedida> findByEstadoTrue();
}
