package com.bastard.isnotfound.model.facturacion;

import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.enums.Moneda;
import com.bastard.isnotfound.model.logistica.Devolucion;
import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.model.ventas.Venta;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "comprobantes",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_comprobantes_serie_correlativo", columnNames = {"serie_id", "correlativo"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Comprobante implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "serie_id", nullable = false)
    private Serie serie;

    @NotNull
    @Column(name = "correlativo", nullable = false)
    private Long correlativo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id")
    private Venta venta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comprobante_referencia_id")
    private Comprobante comprobanteReferencia;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @NotNull
    @Column(name = "fecha_emision", nullable = false)
    private LocalDateTime fechaEmision;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "moneda", length = 3, nullable = false)
    private Moneda moneda = Moneda.PEN;

    @NotNull
    @Column(name = "subtotal", precision = 18, scale = 2, nullable = false)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @NotNull
    @Column(name = "descuento", precision = 18, scale = 2, nullable = false)
    private BigDecimal descuento = BigDecimal.ZERO;

    @NotNull
    @Column(name = "igv", precision = 18, scale = 2, nullable = false)
    private BigDecimal igv = BigDecimal.ZERO;

    @NotNull
    @Column(name = "otros_cargos", precision = 18, scale = 2, nullable = false)
    private BigDecimal otrosCargos = BigDecimal.ZERO;

    @NotNull
    @Column(name = "importe_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal importeTotal = BigDecimal.ZERO;

    @Size(max = 40)
    @Column(name = "motivo", length = 40)
    private String motivo;

    @Size(max = 250)
    @Column(name = "observaciones", length = 250)
    private String observaciones;

    @NotBlank
    @Size(max = 11)
    @Column(name = "emisor_ruc", length = 11, nullable = false)
    private String emisorRuc;

    @NotBlank
    @Size(max = 200)
    @Column(name = "emisor_razon_social", length = 200, nullable = false)
    private String emisorRazonSocial;

    @Size(max = 250)
    @Column(name = "emisor_direccion", length = 250)
    private String emisorDireccion;

    @NotBlank
    @Size(max = 20)
    @Column(name = "receptor_ruc", length = 20, nullable = false)
    private String receptorRuc;

    @NotBlank
    @Size(max = 200)
    @Column(name = "receptor_razon_social", length = 200, nullable = false)
    private String receptorRazonSocial;

    @Size(max = 250)
    @Column(name = "receptor_direccion", length = 250)
    private String receptorDireccion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "devolucion_id")
    private Devolucion devolucion;
}
