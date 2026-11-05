package com.bastard.isnotfound.model.seguridad;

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
@Table(name = "sesiones", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class Sesion implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id_sesion")
    private UUID idSesion;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @NotNull
    @Column(name = "token", length = 32, nullable = false, unique = true)
    private byte[] token;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDateTime fechaInicio = LocalDateTime.now();

    @NotNull
    @Column(name = "fecha_vencimiento", nullable = false)
    private LocalDateTime fechaVencimiento;

    @Size(max = 45)
    @Column(name = "ip", length = 45)
    private String ip;

    @Size(max = 1024)
    @Column(name = "user_agent", length = 1024)
    private String userAgent;

    @Column(name = "estado", nullable = false)
    private Boolean estado = true;

    @Column(name = "ultima_actividad")
    private LocalDateTime ultimaActividad;
}

