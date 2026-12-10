package com.bastard.isnotfound.repository.ventas;

import com.bastard.isnotfound.model.ventas.Cliente;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClienteRepository extends JpaRepository<Cliente, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Cliente c WHERE c.id = :id")
    Optional<Cliente> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT c FROM Cliente c WHERE c.id = :id")
    Optional<Cliente> findByIdParaDocumento(@Param("id") UUID id);

    @Query("""
            SELECT CASE WHEN EXISTS (SELECT 1 FROM Venta v WHERE v.cliente.id = :id)
                       OR EXISTS (SELECT 1 FROM Proforma p WHERE p.cliente.id = :id)
                        THEN true ELSE false END
            """)
    boolean tieneDocumentosComerciales(@Param("id") UUID id);

    Optional<Cliente> findByRuc(String ruc);

    boolean existsByRuc(String ruc);

    boolean existsByRucAndIdNot(String ruc, UUID id);

    List<Cliente> findByEstado(Boolean estado);

    List<Cliente> findByRazonSocialContainingIgnoreCase(String razonSocial);
}

