package com.bastard.isnotfound.model.empresa;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(
    name = "sucursales",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_sucursales_empresa_codigo", columnNames = {"empresa_id", "codigo_establecimiento"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Sucursal implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @NotBlank
    @Size(max = 12)
    @Column(name = "codigo_establecimiento", length = 12, nullable = false)
    private String codigoEstablecimiento;

    @NotBlank
    @Size(max = 100)
    @Column(name = "nombre", length = 100, nullable = false)
    private String nombre;

    @Size(max = 255)
    @Column(name = "direccion", length = 255)
    private String direccion;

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

    @Size(max = 20)
    @Column(name = "telefono", length = 20)
    private String telefono;

    @Size(max = 255)
    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "estado", nullable = false)
    private Boolean estado = true;
}

