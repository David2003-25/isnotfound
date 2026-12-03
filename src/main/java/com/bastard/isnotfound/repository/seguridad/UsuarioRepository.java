package com.bastard.isnotfound.repository.seguridad;

import com.bastard.isnotfound.model.seguridad.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM Usuario u WHERE u.id = :id")
    Optional<Usuario> findByIdForUpdate(@Param("id") UUID id);

    Optional<Usuario> findByCorreo(String correo);

    boolean existsByCorreoAndIdNot(String correo, UUID id);

    boolean existsByCorreo(String correo);

    List<Usuario> findBySucursalId(UUID sucursalId);

    List<Usuario> findByEstado(Boolean estado);

    boolean existsByRolIdAndSucursalIdNot(UUID rolId, UUID sucursalId);

    long countByRolIdAndEstadoTrue(UUID rolId);
    long countByRolEsAdministradorTrueAndSucursalIdAndEstadoTrue(UUID sucursalId);

    long countBySucursalIdAndEstadoTrue(UUID sucursalId);

    @Query("SELECT DISTINCT u FROM Usuario u JOIN u.rol r JOIN r.modulos m WHERE u.estado = true AND m.codigo = :codigo")
    List<Usuario> findActivosConModulo(@Param("codigo") String codigo);

    @Query("SELECT DISTINCT u FROM Usuario u JOIN u.rol r JOIN r.modulos m WHERE u.estado = true AND u.sucursal.id = :sucursalId AND m.codigo = :codigo")
    List<Usuario> findActivosConModuloYSucursal(@Param("codigo") String codigo, @Param("sucursalId") UUID sucursalId);

    List<Usuario> findByNombreContainingIgnoreCaseOrApellidoContainingIgnoreCaseOrCorreoContainingIgnoreCase(
        String nombre, String apellido, String correo
    );
}
