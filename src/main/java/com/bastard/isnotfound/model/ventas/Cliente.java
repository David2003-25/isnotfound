package com.bastard.isnotfound.model.ventas;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "clientes", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class Cliente implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotBlank
    @Size(max = 11)
    @Column(name = "ruc", length = 11, nullable = false, unique = true)
    private String ruc;

    @NotBlank
    @Size(max = 255)
    @Column(name = "razon_social", length = 255, nullable = false)
    private String razonSocial;

    @Size(max = 255)
    @Column(name = "correo_electronico", length = 255)
    private String correoElectronico;

    @Size(max = 12)
    @Column(name = "telefono", length = 12)
    private String telefono;

    @Size(max = 6)
    @Column(name = "ubigeo", length = 6)
    private String ubigeo;

    @Size(max = 50)
    @Column(name = "departamento", length = 50)
    private String departamento;

    @Size(max = 50)
    @Column(name = "provincia", length = 50)
    private String provincia;

    @Size(max = 50)
    @Column(name = "distrito", length = 50)
    private String distrito;

    @Size(max = 255)
    @Column(name = "direccion", length = 255)
    private String direccion;

    @Column(name = "estado", nullable = false)
    private Boolean estado = true;
}

