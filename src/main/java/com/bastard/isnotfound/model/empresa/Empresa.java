package com.bastard.isnotfound.model.empresa;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "empresa", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class Empresa implements Serializable {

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
    @Column(name = "nombre_comercial", length = 255)
    private String nombreComercial;

    @Size(max = 255)
    @Column(name = "direccion_fiscal", length = 255)
    private String direccionFiscal;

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

    @Size(max = 500)
    @Column(name = "logo", length = 500)
    private String logo;

    @Size(max = 30)
    @Column(name = "ambiente", length = 30)
    private String ambiente;

    @Size(max = 500)
    @Column(name = "certificado_path", length = 500)
    private String certificadoPath;

    @Size(max = 1000)
    @Column(name = "certificado_password", length = 1000)
    private String certificadoPassword;

    @Column(name = "certificado_vencimiento")
    private LocalDate certificadoVencimiento;

    @Size(max = 100)
    @Column(name = "sol_usuario", length = 100)
    private String solUsuario;

    @Size(max = 1000)
    @Column(name = "sol_clave", length = 1000)
    private String solClave;

    @Size(max = 255)
    @Column(name = "gre_client_id", length = 255)
    private String greClientId;

    @Size(max = 1000)
    @Column(name = "gre_client_secret", length = 1000)
    private String greClientSecret;

    @Column(name = "creacion", nullable = false, updatable = false)
    private LocalDateTime creacion = LocalDateTime.now();

    @Column(name = "modificacion")
    private LocalDateTime modificacion;

    @PreUpdate
    public void preUpdate() {
        this.modificacion = LocalDateTime.now();
    }
}

