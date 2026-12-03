package com.bastard.isnotfound.model.auditoria;

import com.bastard.isnotfound.model.seguridad.Sesion;
import com.bastard.isnotfound.model.seguridad.Usuario;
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
@Table(name = "auditorias_eventos", schema = "dbo")
@Getter
@Setter
@NoArgsConstructor
public class AuditoriaEvento implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id_auditoria")
    private UUID idAuditoria;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sucursal_id", updatable = false)
    private com.bastard.isnotfound.model.empresa.Sucursal sucursal;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sesion_id")
    private Sesion sesion;

    @NotBlank
    @Size(max = 50)
    @Column(name = "modulo", length = 50, nullable = false)
    private String modulo;

    @NotBlank
    @Size(max = 50)
    @Column(name = "accion", length = 50, nullable = false)
    private String accion;

    @NotBlank
    @Size(max = 100)
    @Column(name = "entidad", length = 100, nullable = false)
    private String entidad;

    @Size(max = 100)
    @Column(name = "entidad_id", length = 100)
    private String entidadId;

    @Column(name = "fecha", nullable = false, updatable = false)
    private LocalDateTime fecha;

    @Size(max = 500)
    @Column(name = "descripcion", length = 500)
    private String descripcion;
}

