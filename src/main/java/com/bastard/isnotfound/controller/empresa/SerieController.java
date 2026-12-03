package com.bastard.isnotfound.controller.empresa;

import com.bastard.isnotfound.dto.empresa.request.CrearSerieRequest;
import com.bastard.isnotfound.service.empresa.SerieService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/serie")
@RequiredArgsConstructor
public class SerieController {

    private final SerieService serieService;

    @GetMapping("/listarPorSucursal/{sucursalId}")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> listarSeriesPorSucursal(@PathVariable UUID sucursalId) {
        return ResponseEntity.ok(serieService.listarPorSucursal(sucursalId));
    }

    @GetMapping("/buscar/{id}")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> consultaSerie(@PathVariable UUID id) {
        return ResponseEntity.ok(serieService.obtenerPorId(id));
    }

    @GetMapping("/listarActivasPorTipo/{sucursalId}")
    @PreAuthorize("hasAnyAuthority('EMPRESA', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarActivasPorTipo(
            @PathVariable UUID sucursalId,
            @RequestParam String tipoDocumento,
            @RequestParam(required = false) UUID facturaId,
            @RequestParam(required = false) UUID almacenId
    ) {
        return ResponseEntity.ok(serieService.listarActivasPorTipo(sucursalId, tipoDocumento, facturaId, almacenId));
    }

    @PostMapping("/registrar")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> registrarSerie(@Valid @RequestBody CrearSerieRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(serieService.registrarSerie(request));
    }

    @PostMapping("/sustituir/{anteriorId}")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> sustituir(@PathVariable UUID anteriorId, @Valid @RequestBody CrearSerieRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(serieService.sustituirSerie(anteriorId, request));
    }

    @PatchMapping("/desactivar/{id}")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> desactivarSerie(@PathVariable UUID id) {
        serieService.desactivarSerie(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{id}")
    @PreAuthorize("hasAuthority('EMPRESA')")
    public ResponseEntity<?> activarSerie(@PathVariable UUID id) {
        serieService.reactivarSerie(id);
        return ResponseEntity.noContent().build();
    }
}
