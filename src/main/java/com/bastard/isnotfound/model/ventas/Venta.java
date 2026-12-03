package com.bastard.isnotfound.model.ventas;

import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.enums.FormaPago;
import com.bastard.isnotfound.model.enums.Moneda;
import com.bastard.isnotfound.model.seguridad.Usuario;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "ventas",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_ventas_serie_correlativo", columnNames = {"serie_id", "correlativo"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Venta implements Serializable {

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

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proforma_id")
    private Proforma proforma;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "fecha_venta", nullable = false)
    private LocalDateTime fechaVenta;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "moneda", length = 3, nullable = false)
    private Moneda moneda = Moneda.PEN;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pago", length = 30, nullable = false)
    private FormaPago formaPago = FormaPago.CONTADO;

    @NotNull
    @Column(name = "subtotal", precision = 18, scale = 2, nullable = false)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @NotNull
    @Column(name = "descuento", precision = 18, scale = 2, nullable = false)
    private BigDecimal descuento = BigDecimal.ZERO;

    @NotNull
    @Column(name = "otros_cargos", precision = 18, scale = 2, nullable = false)
    private BigDecimal otrosCargos = BigDecimal.ZERO;

    @NotNull
    @Column(name = "igv", precision = 18, scale = 2, nullable = false)
    private BigDecimal igv = BigDecimal.ZERO;

    @NotNull
    @Column(name = "importe_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal importeTotal = BigDecimal.ZERO;
}
