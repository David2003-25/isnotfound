package com.bastard.isnotfound.model.facturacion;

import com.bastard.isnotfound.model.ventas.DetalleVenta;
import jakarta.persistence.*;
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
@Table(name = "detalles_comprobante", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class DetalleComprobante implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comprobante_id", nullable = false)
    private Comprobante comprobante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "detalle_venta_id")
    private DetalleVenta detalleVenta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "detalle_referencia_id")
    private DetalleComprobante detalleReferencia;

    @Size(max = 20)
    @Column(name = "codigo_producto", length = 20)
    private String codigoProducto;

    @NotBlank
    @Size(max = 150)
    @Column(name = "nombre_producto", length = 150, nullable = false)
    private String nombreProducto;

    @Size(max = 50)
    @Column(name = "unidad_medida", length = 50)
    private String unidadMedida;

    @NotNull
    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;

    @NotNull
    @Column(name = "precio_unitario", precision = 18, scale = 4, nullable = false)
    private BigDecimal precioUnitario;

    @NotNull
    @Column(name = "descuento", precision = 18, scale = 2, nullable = false)
    private BigDecimal descuento = BigDecimal.ZERO;

    @Size(max = 10)
    @Column(name = "tipo_afeccion", length = 10)
    private String tipoAfeccion;

    @NotNull
    @Column(name = "igv", precision = 18, scale = 2, nullable = false)
    private BigDecimal igv = BigDecimal.ZERO;

    @NotNull
    @Column(name = "total", precision = 18, scale = 2, nullable = false)
    private BigDecimal total;
}
