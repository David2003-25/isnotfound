package com.bastard.isnotfound.repository.seguridad;

import com.bastard.isnotfound.model.seguridad.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    Optional<Usuario> findByCorreo(String correo);

    boolean existsByCorreoAndIdNot(String correo, UUID id);

    boolean existsByCorreo(String correo);

    List<Usuario> findBySucursalId(UUID sucursalId);

    List<Usuario> findByEstado(Boolean estado);

    List<Usuario> findByNombreContainingIgnoreCaseOrApellidoContainingIgnoreCaseOrCorreoContainingIgnoreCase(
        String nombre, String apellido, String correo
    );
}

