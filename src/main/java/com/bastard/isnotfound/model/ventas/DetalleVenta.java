package com.bastard.isnotfound.model.ventas;

import com.bastard.isnotfound.model.catalogo.Producto;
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
@Table(name = "detalles_ventas", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class DetalleVenta implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id", nullable = false)
    private Venta venta;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", nullable = false)
    private Producto producto;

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

    @Size(max = 2)
    @Column(name = "tipo_afeccion", length = 2)
    private String tipoAfeccion;

    @NotNull
    @Column(name = "igv", precision = 10, scale = 2, nullable = false)
    private BigDecimal igv = BigDecimal.ZERO;

    @NotNull
    @Column(name = "total", precision = 10, scale = 2, nullable = false)
    private BigDecimal total;

    @NotNull
    @Column(name = "cantidad_despachada", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadDespachada = BigDecimal.ZERO;
}

