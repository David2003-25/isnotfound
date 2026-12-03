package com.bastard.isnotfound.model.compras;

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
@Table(name = "detalles_pedido", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class DetallePedido implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_proveedor_id", nullable = false)
    private ProductoProveedor productoProveedor;

    @NotNull
    @DecimalMin("0.001")
    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;

    @NotNull
    @Column(name = "precio_unitario", precision = 18, scale = 4, nullable = false)
    private BigDecimal precioUnitario;

    @NotNull
    @Column(name = "descuento", precision = 18, scale = 2, nullable = false)
    private BigDecimal descuento = BigDecimal.ZERO;

    @NotNull
    @Column(name = "total", precision = 18, scale = 2, nullable = false)
    private BigDecimal total;
}
