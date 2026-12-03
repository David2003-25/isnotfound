package com.bastard.isnotfound.repository.seguridad;

import com.bastard.isnotfound.model.seguridad.Sesion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SesionRepository extends JpaRepository<Sesion, UUID> {

    Optional<Sesion> findByJti(String jti);

    List<Sesion> findByUsuarioIdOrderByFechaInicioDesc(UUID usuarioId);

    @Modifying
    @Query("UPDATE Sesion s SET s.revocado = true WHERE s.usuario.id = :usuarioId AND s.revocado = false")
    void revocarSesionesPorUsuario(@Param("usuarioId") UUID usuarioId);
}
