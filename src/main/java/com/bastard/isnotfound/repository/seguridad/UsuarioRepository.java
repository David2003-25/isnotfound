package com.bastard.isnotfound.repository.seguridad;

import com.bastard.isnotfound.model.seguridad.Rol;
import com.bastard.isnotfound.model.seguridad.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM Usuario u WHERE u.id = :id AND u.sucursal.empresa.id = :empresaId")
    Optional<Usuario> findByIdAndSucursalEmpresaIdForUpdate(@Param("id") UUID id, @Param("empresaId") UUID empresaId);

    @Query("SELECT u.sucursal.empresa.id FROM Usuario u WHERE u.id = :usuarioId")
    Optional<UUID> findEmpresaIdByUsuarioId(@Param("usuarioId") UUID usuarioId);

    Optional<Usuario> findByCorreo(String correo);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT u FROM Usuario u WHERE u.correo = :correo")
    Optional<Usuario> findByCorreoParaIniciarSesion(@Param("correo") String correo);

    Optional<Usuario> findByIdAndSucursalEmpresaId(UUID id, UUID empresaId);
    Optional<Usuario> findByCorreoAndSucursalEmpresaId(String correo, UUID empresaId);
    Optional<Usuario> findByIdAndSucursalId(UUID id, UUID sucursalId);

    boolean existsByCorreoAndIdNot(String correo, UUID id);

    boolean existsByCorreo(String correo);

    @EntityGraph(attributePaths = {"sucursal", "rol"})
    List<Usuario> findBySucursalId(UUID sucursalId);

    @EntityGraph(attributePaths = {"sucursal", "rol"})
    List<Usuario> findBySucursalEmpresaId(UUID empresaId);

    @EntityGraph(attributePaths = {"sucursal", "rol"})
    List<Usuario> findBySucursalEmpresaIdAndEstado(UUID empresaId, Boolean estado);

    boolean existsByRolIdAndSucursalEmpresaIdAndSucursalEstadoTrueAndEstadoTrue(UUID rolId, UUID empresaId);

    long countBySucursalIdAndEstadoTrue(UUID sucursalId);

    @Query("""
            SELECT DISTINCT r FROM Usuario u JOIN u.rol r JOIN FETCH r.modulos
            WHERE u.estado = true AND u.sucursal.estado = true AND u.sucursal.empresa.id = :empresaId
            """)
    List<Rol> findRolesActivosDeEmpresa(@Param("empresaId") UUID empresaId);

    @Query("SELECT DISTINCT u FROM Usuario u JOIN u.rol r JOIN r.modulos m WHERE u.estado = true AND m.codigo = :codigo")
    List<Usuario> findActivosConModulo(@Param("codigo") String codigo);

    @Query("SELECT DISTINCT u FROM Usuario u JOIN u.rol r JOIN r.modulos m WHERE u.estado = true AND u.sucursal.id = :sucursalId AND m.codigo = :codigo")
    List<Usuario> findActivosConModuloYSucursal(@Param("codigo") String codigo, @Param("sucursalId") UUID sucursalId);

    @EntityGraph(attributePaths = {"sucursal", "rol"})
    @Query("""
            SELECT u FROM Usuario u WHERE u.sucursal.empresa.id = :empresaId AND (
                LOWER(u.nombre) LIKE LOWER(:patron) ESCAPE '!'
                OR LOWER(u.apellido) LIKE LOWER(:patron) ESCAPE '!'
                OR LOWER(u.correo) LIKE LOWER(:patron) ESCAPE '!')
            """)
    List<Usuario> buscarEnEmpresa(@Param("empresaId") UUID empresaId, @Param("patron") String patron);
}
