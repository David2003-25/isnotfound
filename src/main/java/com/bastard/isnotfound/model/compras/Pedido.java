package com.bastard.isnotfound.model.compras;

import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.enums.EstadoPedido;
import com.bastard.isnotfound.model.enums.Moneda;
import com.bastard.isnotfound.model.seguridad.Usuario;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "pedidos",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_pedidos_serie_correlativo", columnNames = {"serie_id", "correlativo"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Pedido implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proveedor_id", nullable = false)
    private Proveedor proveedor;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "serie_id", nullable = false)
    private Serie serie;

    @NotNull
    @Column(name = "correlativo", nullable = false)
    private Long correlativo;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "moneda", length = 3, nullable = false)
    private Moneda moneda = Moneda.PEN;

    @NotNull
    @Column(name = "tasa_impuesto", precision = 5, scale = 2, nullable = false)
    private BigDecimal tasaImpuesto = new BigDecimal("0.18");

    @NotNull
    @Column(name = "subtotal", precision = 18, scale = 2, nullable = false)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @NotNull
    @Column(name = "descuentos", precision = 18, scale = 2, nullable = false)
    private BigDecimal descuentos = BigDecimal.ZERO;

    @NotNull
    @Column(name = "otros_cargos", precision = 18, scale = 2, nullable = false)
    private BigDecimal otrosCargos = BigDecimal.ZERO;

    @NotNull
    @Column(name = "igv", precision = 18, scale = 2, nullable = false)
    private BigDecimal igv = BigDecimal.ZERO;

    @NotNull
    @Column(name = "importe_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal importeTotal = BigDecimal.ZERO;

    @Column(name = "fecha_estimada")
    private LocalDate fechaEstimada;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", length = 20, nullable = false)
    private EstadoPedido estado = EstadoPedido.REGISTRADO;
}
