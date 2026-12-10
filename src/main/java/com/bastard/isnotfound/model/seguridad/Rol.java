package com.bastard.isnotfound.model.seguridad;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity 
@Table(name = "roles", schema = "dbo")
@Getter 
@Setter 
@NoArgsConstructor 
public class Rol {

    @Id 
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @Size(max = 50)
    @Column(name = "name", length = 50, unique = true)
    private String nombre;

    // Campo legado para compatibilidad con las migraciones aplicadas.
    @Column(name = "es_administrador", nullable = false)
    private Boolean esAdministrador = false;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable (
        name = "roles_modulos",
        schema = "dbo",
        joinColumns = @JoinColumn(name = "id_rol", referencedColumnName = "id"),
        inverseJoinColumns = @JoinColumn (name = "id_modulo", referencedColumnName = "id")
    )
    private Set<Modulo> modulos = new HashSet<>();
}
