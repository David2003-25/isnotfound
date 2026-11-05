package com.bastard.isnotfound.model.catalogo;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(
    name = "productos_presentaciones",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_presentaciones_producto_nombre", columnNames = {"producto_id", "nombre"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class ProductoPresentacion implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @NotBlank
    @Size(max = 100)
    @Column(name = "nombre", length = 100, nullable = false)
    private String nombre;

    @NotNull
    @DecimalMin("0.001")
    @Column(name = "cantidad_presentacion", precision = 10, scale = 3, nullable = false)
    private BigDecimal cantidadPresentacion;

    @Column(name = "estado", nullable = false)
    private Boolean estado = true;
}

