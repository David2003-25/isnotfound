package com.bastard.isnotfound.model.empresa;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(
    name = "series",
    schema = "dbo",
    uniqueConstraints = {
        @UniqueConstraint(name = "UQ_series_sucursal_tipo_serie", columnNames = {"sucursal_id", "tipo_documento", "serie"})
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Serie implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sucursal_id", nullable = false)
    private Sucursal sucursal;

    @NotBlank
    @Size(max = 30)
    @Column(name = "tipo_documento", length = 30, nullable = false)
    private String tipoDocumento;

    @NotBlank
    @Size(max = 12)
    @Column(name = "serie", length = 12, nullable = false)
    private String serie;

    @Column(name = "estado", nullable = false)
    private Boolean estado = true;

    @NotNull
    @Min(0)
    @Column(name = "ultimo_correlativo", nullable = false)
    private Long ultimoCorrelativo = 0L;
}

