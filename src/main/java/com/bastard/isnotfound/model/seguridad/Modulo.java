package com.bastard.isnotfound.model.seguridad;

import java.util.UUID;

import jakarta.validation.constraints.Size;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity 
@Table(name = "modulos", schema = "dbo")
@Getter 
@Setter 
@NoArgsConstructor 
public class Modulo {

    @Id 
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @Size(max = 100)
    @Column(name = "nombre", length = 100)
    private String nombre;

    @Size(max = 50)
    @Column(name = "codigo", length = 50)
    private String codigo;
    
}
