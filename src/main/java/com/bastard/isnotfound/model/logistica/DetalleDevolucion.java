package com.bastard.isnotfound.model.logistica;

import com.bastard.isnotfound.model.seguridad.Usuario;
import com.bastard.isnotfound.model.ventas.DetalleVenta;
import jakarta.persistence.*;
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
@Table(name = "detalles_devolucion", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class DetalleDevolucion implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "devolucion_id", nullable = false)
    private Devolucion devolucion;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "detalle_venta_id", nullable = false)
    private DetalleVenta detalleVenta;

    @NotNull
    @Column(name = "cantidad_recibida", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadRecibida;

    @Column(name = "cantidad_apta", precision = 18, scale = 3)
    private BigDecimal cantidadApta;

    @Column(name = "cantidad_baja", precision = 18, scale = 3)
    private BigDecimal cantidadBaja;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_evaluacion_id")
    private Usuario usuarioEvaluacion;

    @Column(name = "fecha_evaluacion")
    private LocalDateTime fechaEvaluacion;

    @Size(max = 250)
    @Column(name = "observacion_evaluacion", length = 250)
    private String observacionEvaluacion;
}
