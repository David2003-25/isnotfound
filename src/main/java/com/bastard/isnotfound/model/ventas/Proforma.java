package com.bastard.isnotfound.model.ventas;

import com.bastard.isnotfound.model.seguridad.Usuario;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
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
@Table(name = "proformas", schema = "dbo")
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

    @Size(max = 12)
    @Column(name = "serie", length = 12)
    private String serie;

    @Size(max = 20)
    @Column(name = "numero_correlativo", length = 20)
    private String numeroCorrelativo;

    @NotNull
    @Column(name = "fecha_proforma", nullable = false)
    private LocalDate fechaProforma;

    @Column(name = "fecha_vencimiento")
    private LocalDate fechaVencimiento;

    @NotNull
    @Column(name = "subtotal", precision = 10, scale = 2, nullable = false)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @NotNull
    @Column(name = "descuento", precision = 10, scale = 2, nullable = false)
    private BigDecimal descuento = BigDecimal.ZERO;

    @NotNull
    @Column(name = "otros_cargos", precision = 10, scale = 2, nullable = false)
    private BigDecimal otrosCargos = BigDecimal.ZERO;

    @NotNull
    @Column(name = "igv", precision = 10, scale = 2, nullable = false)
    private BigDecimal igv = BigDecimal.ZERO;

    @NotNull
    @Column(name = "importe_total", precision = 10, scale = 2, nullable = false)
    private BigDecimal importeTotal = BigDecimal.ZERO;

    @NotBlank
    @Size(max = 20)
    @Column(name = "estado", length = 20, nullable = false)
    private String estado;

    @Size(max = 255)
    @Column(name = "observaciones", length = 255)
    private String observaciones;
}

