package com.bastard.isnotfound.controller.logistica;

import com.bastard.isnotfound.dto.logistica.request.RegistrarGreVentaRequest;
import com.bastard.isnotfound.dto.logistica.response.GuiaRemisionResponse;
import com.bastard.isnotfound.service.logistica.GuiaRemisionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/gre")
@PreAuthorize("hasAnyAuthority('VENTAS', 'ALMACENES')")
@RequiredArgsConstructor
public class GuiaRemisionController {

    private final GuiaRemisionService guiaRemisionService;

    @GetMapping("/listarTodo")
    public ResponseEntity<List<GuiaRemisionResponse>> listarTodas() {
        return ResponseEntity.ok(guiaRemisionService.listarTodas());
    }

    @GetMapping("/buscar/{id}")
    public ResponseEntity<GuiaRemisionResponse> buscarPorId(@PathVariable UUID id) {
        return ResponseEntity.ok(guiaRemisionService.obtenerPorId(id));
    }

    @GetMapping("/listarPorVenta/{ventaId}")
    public ResponseEntity<List<GuiaRemisionResponse>> listarPorVenta(@PathVariable UUID ventaId) {
        return ResponseEntity.ok(guiaRemisionService.listarPorVenta(ventaId));
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> descargarPdf(@PathVariable UUID id) {
        byte[] pdf = guiaRemisionService.generarPdfSimulado(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=gre-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/registrar")
    @PreAuthorize("hasAnyAuthority('VENTAS', 'ALMACENES')")
    public ResponseEntity<GuiaRemisionResponse> registrarGreVenta(@Valid @RequestBody RegistrarGreVentaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(guiaRemisionService.registrarGreVenta(request));
    }
}
