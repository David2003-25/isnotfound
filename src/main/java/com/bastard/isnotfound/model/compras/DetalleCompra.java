package com.bastard.isnotfound.model.compras;

import com.bastard.isnotfound.model.catalogo.ProductoPresentacion;
import com.bastard.isnotfound.model.catalogo.ProductoProveedor;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "detalles_compra", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class DetalleCompra implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "compra_id", nullable = false)
    private Compra compra;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_proveedor_id", nullable = false)
    private ProductoProveedor productoProveedor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_presentacion_id")
    private ProductoPresentacion productoPresentacion;

    @NotNull
    @DecimalMin("0.001")
    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;

    @NotNull
    @Column(name = "precio_unitario", precision = 10, scale = 2, nullable = false)
    private BigDecimal precioUnitario;

    @NotNull
    @Column(name = "descuento", precision = 10, scale = 2, nullable = false)
    private BigDecimal descuento = BigDecimal.ZERO;

    @NotNull
    @Column(name = "total", precision = 10, scale = 2, nullable = false)
    private BigDecimal total;
}

