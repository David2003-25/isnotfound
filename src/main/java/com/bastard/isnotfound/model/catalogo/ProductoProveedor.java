package com.bastard.isnotfound.model.catalogo;

import com.bastard.isnotfound.model.compras.Proveedor;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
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
    name = "productos_proveedor",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_prodproveedor_par", columnNames = {"producto_id", "proveedor_id"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class ProductoProveedor implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id", nullable = false)
    private Proveedor proveedor;

    @DecimalMin("0.0")
    @Column(name = "precio_referencial", precision = 18, scale = 4)
    private BigDecimal precioReferencial;

    @Size(max = 50)
    @Column(name = "codigo_proveedor", length = 50)
    private String codigoProveedor;

    @Size(max = 3)
    @Column(name = "moneda", length = 3)
    private String moneda;

    @Column(name = "estado", nullable = false)
    private Boolean estado = true;
}

