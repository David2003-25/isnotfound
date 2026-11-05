package com.bastard.isnotfound.model.compras;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(
    name = "proveedores",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_proveedores_documento", columnNames = {"tipo_documento", "numero_documento"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Proveedor implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @Size(max = 11)
    @Column(name = "tipo_documento", length = 11)
    private String tipoDocumento;

    @Size(max = 25)
    @Column(name = "numero_documento", length = 25)
    private String numeroDocumento;

    @NotBlank
    @Size(max = 255)
    @Column(name = "razon_social", length = 255, nullable = false)
    private String razonSocial;

    @Size(max = 255)
    @Column(name = "correo_electronico", length = 255)
    private String correoElectronico;

    @Size(max = 255)
    @Column(name = "nombre_comercial", length = 255)
    private String nombreComercial;

    @Size(max = 15)
    @Column(name = "telefono", length = 15)
    private String telefono;

    @Size(max = 25)
    @Column(name = "pais", length = 25)
    private String pais;

    @Size(max = 255)
    @Column(name = "direccion", length = 255)
    private String direccion;

    @Column(name = "estado", nullable = false)
    private Boolean estado = true;

    @Size(max = 150)
    @Column(name = "contacto", length = 150)
    private String contacto;
}

