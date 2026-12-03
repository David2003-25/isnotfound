package com.bastard.isnotfound.model.logistica;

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
@Table(name = "detalles_guia_remision", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class DetalleGuiaRemision implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "guia_remision_id", nullable = false)
    private GuiaRemision guiaRemision;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "detalle_venta_id")
    private DetalleVenta detalleVenta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "detalle_traslado_id")
    private DetalleTraslado detalleTraslado;

    @NotNull
    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;

    @NotBlank
    @Size(max = 20)
    @Column(name = "codigo_producto", length = 20, nullable = false)
    private String codigoProducto;

    @NotBlank
    @Size(max = 150)
    @Column(name = "nombre_producto", length = 150, nullable = false)
    private String nombreProducto;

    @Size(max = 50)
    @Column(name = "unidad_medida", length = 50)
    private String unidadMedida;
}
