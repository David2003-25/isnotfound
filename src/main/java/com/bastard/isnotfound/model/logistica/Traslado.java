package com.bastard.isnotfound.model.logistica;

import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.inventario.Almacen;
import com.bastard.isnotfound.model.seguridad.Usuario;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "traslados",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_traslados_serie_correlativo", columnNames = {"serie_id", "correlativo"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Traslado implements Serializable {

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
    @JoinColumn(name = "almacen_origen_id", nullable = false)
    private Almacen almacenOrigen;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_destino_id", nullable = false)
    private Almacen almacenDestino;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @NotNull
    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;

    @Size(max = 250)
    @Column(name = "observaciones", length = 250)
    private String observaciones;
}
