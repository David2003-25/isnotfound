package com.bastard.isnotfound.model.inventario;

import com.bastard.isnotfound.model.catalogo.Producto;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(
    name = "productos_almacenes",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_pa_almacen_producto", columnNames = {"almacen_id", "producto_id"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class ProductoAlmacen implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_id", nullable = false)
    private Almacen almacen;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

    @NotNull
    @Column(name = "stock_fisico", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockFisico = BigDecimal.ZERO;

    @NotNull
    @Column(name = "stock_revision", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockRevision = BigDecimal.ZERO;
}

