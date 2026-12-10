package com.bastard.isnotfound.controller.ventas;

import com.bastard.isnotfound.dto.ventas.request.CrearProformaRequest;
import com.bastard.isnotfound.service.ventas.ProformaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/proforma")
@PreAuthorize("hasAuthority('VENTAS')")
@RequiredArgsConstructor
public class ProformaController {

    private final ProformaService proformaService;

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> descargarPdf(@PathVariable UUID id) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=proforma-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(proformaService.generarPdf(id));
    }

    @GetMapping("/listarTodo")
    public ResponseEntity<?> listarTodas() {
        return ResponseEntity.ok(proformaService.listarTodas());
    }

    @GetMapping("/buscar/{id}")
    public ResponseEntity<?> consultaProforma(@PathVariable UUID id) {
        return ResponseEntity.ok(proformaService.obtenerPorId(id));
    }

    @GetMapping("/listarPorCliente/{clienteId}")
    public ResponseEntity<?> listarPorCliente(@PathVariable UUID clienteId) {
        return ResponseEntity.ok(proformaService.listarPorCliente(clienteId));
    }

    @GetMapping("/listarPorEstado")
    public ResponseEntity<?> listarPorEstado(@RequestParam String estado) {
        return ResponseEntity.ok(proformaService.listarPorEstado(estado));
    }

    @GetMapping("/{id}/detalles")
    public ResponseEntity<?> listarDetalles(@PathVariable UUID id) {
        return ResponseEntity.ok(proformaService.listarDetalles(id));
    }

    @PostMapping("/crear")
    public ResponseEntity<?> crearProforma(@Valid @RequestBody CrearProformaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(proformaService.crearProforma(request));
    }

    @PatchMapping("/cancelar/{id}")
    public ResponseEntity<?> cancelarProforma(@PathVariable UUID id) {
        proformaService.cancelarProforma(id);
        return ResponseEntity.noContent().build();
    }
}
