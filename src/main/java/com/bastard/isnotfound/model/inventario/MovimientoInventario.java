package com.bastard.isnotfound.model.inventario;

import com.bastard.isnotfound.model.seguridad.Usuario;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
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
@Table(name = "movimientos_inventario", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class MovimientoInventario implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_almacen_id", nullable = false)
    private ProductoAlmacen productoAlmacen;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(name = "fecha_movimiento", nullable = false)
    private LocalDateTime fechaMovimiento = LocalDateTime.now();

    @NotBlank
    @Size(max = 2)
    @Column(name = "tipo", length = 2, nullable = false)
    private String tipo; // "EN" o "SA"

    @NotBlank
    @Size(max = 30)
    @Column(name = "origen_tipo", length = 30, nullable = false)
    private String origenTipo;

    @Column(name = "documento_origen_id")
    private UUID documentoOrigenId;

    @NotNull
    @Column(name = "stock_inicial", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockInicial;

    @NotNull
    @DecimalMin("0.001")
    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;

    @NotNull
    @Column(name = "stock_resultante", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockResultante;

    @Size(max = 500)
    @Column(name = "descripcion", length = 500)
    private String descripcion;
}

