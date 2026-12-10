package com.bastard.isnotfound.repository.compras;

import com.bastard.isnotfound.model.compras.Proveedor;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProveedorRepository extends JpaRepository<Proveedor, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Proveedor p WHERE p.id = :id")
    Optional<Proveedor> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT p FROM Proveedor p WHERE p.id = :id")
    Optional<Proveedor> findByIdParaDocumento(@Param("id") UUID id);

    @Query("""
            SELECT CASE WHEN EXISTS (SELECT 1 FROM Pedido p WHERE p.proveedor.id = :id)
                       OR EXISTS (SELECT 1 FROM Compra c WHERE c.proveedor.id = :id)
                        THEN true ELSE false END
            """)
    boolean tieneDocumentosComerciales(@Param("id") UUID id);

    Optional<Proveedor> findByTipoDocumentoAndNumeroDocumento(String tipoDocumento, String numeroDocumento);

    boolean existsByTipoDocumentoAndNumeroDocumento(String tipoDocumento, String numeroDocumento);

    boolean existsByTipoDocumentoAndNumeroDocumentoAndIdNot(String tipoDocumento, String numeroDocumento, UUID id);

    List<Proveedor> findByEstado(Boolean estado);
}

