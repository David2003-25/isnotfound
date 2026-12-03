package com.bastard.isnotfound.controller.auditoria;

import com.bastard.isnotfound.model.auditoria.AuditoriaEvento;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import com.bastard.isnotfound.repository.auditoria.AuditoriaEventoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/auditoria")
@PreAuthorize("hasAuthority('USUARIOS')")
@RequiredArgsConstructor
public class AuditoriaController {

    private final com.bastard.isnotfound.service.seguridad.UsuarioActualService usuarioActualService;
    private final AuditoriaEventoRepository auditoriaEventoRepository;

    public record AuditoriaEventoResponse(
            UUID id,
            UUID usuarioId,
            String usuarioNombre,
            String modulo,
            String accion,
            String entidad,
            String entidadId,
            LocalDateTime fecha,
            String descripcion
    ) {}

    @GetMapping("/listar")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public ResponseEntity<Page<AuditoriaEventoResponse>> listarEventos(
            @RequestParam(required = false) UUID usuarioId,
            @RequestParam(required = false) String modulo,
            @RequestParam(required = false) String accion,
            @RequestParam(required = false) String entidad,
            @RequestParam(required = false) String entidadId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ReglaNegocioException("La fecha desde no puede ser posterior a hasta");
        }
        UUID sucursalId = usuarioActualService.obtenerSucursalId();
        Specification<AuditoriaEvento> filtros = (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            condiciones.add(cb.equal(root.get("sucursal").get("id"), sucursalId));
            if (usuarioId != null) condiciones.add(cb.equal(root.get("usuario").get("id"), usuarioId));
            if (modulo != null && !modulo.isBlank()) condiciones.add(cb.equal(cb.upper(root.get("modulo")), modulo.trim().toUpperCase(java.util.Locale.ROOT)));
            if (accion != null && !accion.isBlank()) condiciones.add(cb.equal(cb.upper(root.get("accion")), accion.trim().toUpperCase(java.util.Locale.ROOT)));
            if (entidad != null && !entidad.isBlank()) condiciones.add(cb.equal(cb.upper(root.get("entidad")), entidad.trim().toUpperCase(java.util.Locale.ROOT)));
            if (entidadId != null && !entidadId.isBlank()) condiciones.add(cb.equal(root.get("entidadId"), entidadId.trim()));
            if (desde != null) condiciones.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("fecha"), desde));
            if (hasta != null) condiciones.add(cb.lessThanOrEqualTo(root.<LocalDateTime>get("fecha"), hasta));
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<AuditoriaEvento> eventos = auditoriaEventoRepository.findAll(filtros,
                PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "fecha", "idAuditoria")));

        Page<AuditoriaEventoResponse> dtoPage = eventos.map(e -> new AuditoriaEventoResponse(
                e.getIdAuditoria(),
                e.getUsuario() != null ? e.getUsuario().getId() : null,
                e.getUsuario() != null ? e.getUsuario().getNombre() + " " + e.getUsuario().getApellido() : "Sistema / Anónimo",
                e.getModulo(),
                e.getAccion(),
                e.getEntidad(),
                e.getEntidadId(),
                e.getFecha(),
                e.getDescripcion()
        ));
        return ResponseEntity.ok(dtoPage);
    }
}
