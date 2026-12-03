package com.bastard.isnotfound.controller.facturacion;

import com.bastard.isnotfound.dto.facturacion.request.EmitirNotaRequest;
import com.bastard.isnotfound.dto.facturacion.response.ComprobanteResponse;
import com.bastard.isnotfound.service.facturacion.ComprobanteService;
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
@RequestMapping("/api/comprobante")
@PreAuthorize("hasAuthority('VENTAS')")
@RequiredArgsConstructor
public class ComprobanteController {

    private final ComprobanteService comprobanteService;

    @GetMapping("/buscar/{id}")
    public ResponseEntity<ComprobanteResponse> buscarPorId(@PathVariable UUID id) {
        return ResponseEntity.ok(comprobanteService.obtenerPorId(id));
    }

    @GetMapping("/listarPorVenta/{ventaId}")
    public ResponseEntity<List<ComprobanteResponse>> listarPorVenta(@PathVariable UUID ventaId) {
        return ResponseEntity.ok(comprobanteService.listarPorVenta(ventaId));
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> descargarPdf(@PathVariable UUID id) {
        byte[] pdf = comprobanteService.generarPdfSimulado(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=comprobante-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @PostMapping("/notaCredito")
    public ResponseEntity<ComprobanteResponse> emitirNotaCredito(@Valid @RequestBody EmitirNotaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(comprobanteService.emitirNotaCredito(request));
    }

    @PostMapping("/notaDebito")
    public ResponseEntity<ComprobanteResponse> emitirNotaDebito(@Valid @RequestBody EmitirNotaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(comprobanteService.emitirNotaDebito(request));
    }
}
