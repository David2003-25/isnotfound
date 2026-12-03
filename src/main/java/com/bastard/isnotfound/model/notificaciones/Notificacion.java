package com.bastard.isnotfound.model.notificaciones;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "notificaciones", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class Notificacion implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sucursal_id", updatable = false)
    private com.bastard.isnotfound.model.empresa.Sucursal sucursal;

    @NotBlank
    @Size(max = 50)
    @Column(name = "titulo", length = 50, nullable = false)
    private String titulo;

    @Size(max = 255)
    @Column(name = "descripcion", length = 255)
    private String descripcion;

    @Column(name = "fecha_notificacion", nullable = false)
    private LocalDateTime fechaNotificacion ;

    @NotBlank
    @Size(max = 2)
    @Column(name = "tipo", length = 2, nullable = false)
    private String tipo;
}

