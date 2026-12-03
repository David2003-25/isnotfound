package com.bastard.isnotfound.model.logistica;

import com.bastard.isnotfound.model.empresa.Serie;
import com.bastard.isnotfound.model.inventario.Almacen;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "guias_remision",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_gre_serie_correlativo", columnNames = {"serie_id", "correlativo"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class GuiaRemision implements Serializable {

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
    @JoinColumn(name = "traslado_id")
    private Traslado traslado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "almacen_origen_id")
    private Almacen almacenOrigen;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @NotBlank
    @Size(max = 30)
    @Column(name = "motivo_traslado", length = 30, nullable = false)
    private String motivoTraslado;

    @NotNull
    @Column(name = "fecha_emision", nullable = false)
    private LocalDateTime fechaEmision;

    @NotNull
    @Column(name = "fecha_inicio_traslado", nullable = false)
    private LocalDate fechaInicioTraslado;

    @Size(max = 250)
    @Column(name = "observaciones", length = 250)
    private String observaciones;

    @NotBlank
    @Size(max = 20)
    @Column(name = "modalidad_transporte", length = 20, nullable = false)
    private String modalidadTransporte;

    @Size(max = 11)
    @Column(name = "transportista_ruc", length = 11)
    private String transportistaRuc;

    @Size(max = 200)
    @Column(name = "transportista_razon_social", length = 200)
    private String transportistaRazonSocial;

    @Size(max = 20)
    @Column(name = "placa_vehiculo", length = 20)
    private String placaVehiculo;

    @Size(max = 15)
    @Column(name = "conductor_dni", length = 15)
    private String conductorDni;

    @Size(max = 150)
    @Column(name = "conductor_nombre", length = 150)
    private String conductorNombre;

    @Size(max = 30)
    @Column(name = "conductor_licencia", length = 30)
    private String conductorLicencia;

    @Size(max = 6)
    @Column(name = "ubigeo_partida", length = 6)
    private String ubigeoPartida;

    @NotBlank
    @Size(max = 250)
    @Column(name = "direccion_partida", length = 250, nullable = false)
    private String direccionPartida;

    @Size(max = 6)
    @Column(name = "ubigeo_llegada", length = 6)
    private String ubigeoLlegada;

    @NotBlank
    @Size(max = 250)
    @Column(name = "direccion_llegada", length = 250, nullable = false)
    private String direccionLlegada;

    @NotBlank
    @Size(max = 20)
    @Column(name = "destinatario_ruc", length = 20, nullable = false)
    private String destinatarioRuc;

    @NotBlank
    @Size(max = 200)
    @Column(name = "destinatario_razon_social", length = 200, nullable = false)
    private String destinatarioRazonSocial;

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
}
