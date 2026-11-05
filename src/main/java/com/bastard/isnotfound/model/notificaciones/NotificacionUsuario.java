package com.bastard.isnotfound.model.notificaciones;

import com.bastard.isnotfound.model.seguridad.Usuario;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
    name = "notificaciones_usuarios",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_nu_notificacion_usuario", columnNames = {"notificacion_id", "usuario_id"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class NotificacionUsuario implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "notificacion_id", nullable = false)
    private Notificacion notificacion;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "leida", nullable = false)
    private Boolean leida = false;

    @Column(name = "fecha_lectura")
    private LocalDateTime fechaLectura;
}

