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
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Size(max = 36)
    @NotNull
    @Column(name = "jti", nullable = false, unique = true, length = 36)
    private String jti;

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

    @Column(name = "revocado", nullable = false)
    private Boolean revocado = false;

    @Column(name = "ultima_actividad")
    private LocalDateTime ultimaActividad;
}

