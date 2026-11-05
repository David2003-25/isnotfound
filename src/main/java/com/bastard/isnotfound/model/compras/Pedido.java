package com.bastard.isnotfound.model.compras;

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
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "pedidos", schema = "dbo")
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

    @Size(max = 12)
    @Column(name = "serie", length = 12)
    private String serie;

    @Size(max = 20)
    @Column(name = "correlativo", length = 20)
    private String correlativo;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro = LocalDateTime.now();

    @NotBlank
    @Size(max = 3)
    @Column(name = "moneda", length = 3, nullable = false)
    private String moneda;

    @NotNull
    @Column(name = "subtotal", precision = 10, scale = 2, nullable = false)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @NotNull
    @Column(name = "descuentos", precision = 10, scale = 2, nullable = false)
    private BigDecimal descuentos = BigDecimal.ZERO;

    @NotNull
    @Column(name = "otros_cargos", precision = 10, scale = 2, nullable = false)
    private BigDecimal otrosCargos = BigDecimal.ZERO;

    @NotNull
    @Column(name = "igv", precision = 10, scale = 2, nullable = false)
    private BigDecimal igv = BigDecimal.ZERO;

    @NotNull
    @Column(name = "importe_total", precision = 10, scale = 2, nullable = false)
    private BigDecimal importeTotal = BigDecimal.ZERO;

    @Column(name = "fecha_estimada")
    private LocalDate fechaEstimada;

    @NotBlank
    @Size(max = 20)
    @Column(name = "estado", length = 20, nullable = false)
    private String estado;
}

