package com.bastard.isnotfound.repository.seguridad;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bastard.isnotfound.model.seguridad.Rol;

public interface RolRepository extends JpaRepository<Rol, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Rol r WHERE r.id = :id")
    Optional<Rol> findByIdForUpdate(@Param("id") UUID id);

    Optional<Rol> findByNombre(String nombre);

    @Query("SELECT DISTINCT r FROM Rol r LEFT JOIN FETCH r.modulos")
    List<Rol> findAllConModulos();

    boolean existsByNombre(String nombre);
}
