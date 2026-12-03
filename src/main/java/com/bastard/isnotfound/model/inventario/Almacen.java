package com.bastard.isnotfound.model.inventario;

import com.bastard.isnotfound.model.empresa.Sucursal;
import com.bastard.isnotfound.model.seguridad.Usuario;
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
    name = "almacenes",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_almacenes_sucursal_codigo", columnNames = {"sucursal_id", "codigo"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Almacen implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sucursal_id", nullable = false, updatable = false)
    private Sucursal sucursal;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsable_id")
    private Usuario responsable;

    @NotBlank
    @Size(max = 8)
    @Column(name = "codigo", length = 8, nullable = false)
    private String codigo;

    @Size(max = 100)
    @Column(name = "ubicacion", length = 100)
    private String ubicacion;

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

    @Column(name = "estado", nullable = false)
    private Boolean estado = true;
}

