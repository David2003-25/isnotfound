package com.bastard.isnotfound.model.ventas;

import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.enums.EstadoProforma;
import com.bastard.isnotfound.model.enums.Moneda;
import com.bastard.isnotfound.model.seguridad.Usuario;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
    name = "proformas",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_proformas_serie_correlativo", columnNames = {"serie_id", "correlativo"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Proforma implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "serie_id", nullable = false)
    private Serie serie;

    @NotNull
    @Column(name = "correlativo", nullable = false)
    private Long correlativo;

    @NotNull
    @Column(name = "fecha_proforma", nullable = false)
    private LocalDate fechaProforma;

    @Column(name = "fecha_vencimiento")
    private LocalDate fechaVencimiento;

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
    @Column(name = "otros_cargos", precision = 18, scale = 2, nullable = false)
    private BigDecimal otrosCargos = BigDecimal.ZERO;

    @NotNull
    @Column(name = "igv", precision = 18, scale = 2, nullable = false)
    private BigDecimal igv = BigDecimal.ZERO;

    @NotNull
    @Column(name = "importe_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal importeTotal = BigDecimal.ZERO;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", length = 20, nullable = false)
    private EstadoProforma estado = EstadoProforma.VIGENTE;

    @Size(max = 255)
    @Column(name = "observaciones", length = 255)
    private String observaciones;
}
