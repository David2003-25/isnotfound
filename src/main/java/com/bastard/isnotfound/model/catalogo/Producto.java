package com.bastard.isnotfound.model.catalogo;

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
@Table(name = "productos", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class Producto implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_medida_id", nullable = false)
    private UnidadMedida unidadMedida;

    @NotBlank
    @Size(max = 100)
    @Column(name = "nombre", length = 100, nullable = false)
    private String nombre;

    @NotBlank
    @Size(max = 8)
    @Column(name = "codigo_producto", length = 8, nullable = false, unique = true)
    private String codigoProducto;

    @Column(name = "peso_unitario", precision = 18, scale = 3)
    private BigDecimal pesoUnitario;

    @Column(name = "precio_unitario_venta", precision = 18, scale = 4)
    private BigDecimal precioUnitarioVenta;

    @NotNull
    @Column(name = "stock_minimo", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockMinimo = BigDecimal.ZERO;

    @NotNull
    @Column(name = "stock_fisico", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockFisico = BigDecimal.ZERO;

    @NotNull
    @Column(name = "stock_reservado", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockReservado = BigDecimal.ZERO;

    @NotNull
    @Column(name = "stock_revision", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockRevision = BigDecimal.ZERO;

    @Column(name = "stock_disponible", insertable = false, updatable = false)
    private BigDecimal stockDisponible;

    @Column(name = "foto_url", length = 500)
    private String fotoUrl;

    @Column(name = "estado", nullable = false)
    private Boolean estado = true;
}

