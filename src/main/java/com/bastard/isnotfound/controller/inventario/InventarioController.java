package com.bastard.isnotfound.controller.inventario;

import com.bastard.isnotfound.dto.inventario.request.RegistrarAjusteInventarioRequest;
import com.bastard.isnotfound.service.inventario.InventarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventario")
@RequiredArgsConstructor
public class InventarioController {

    private final InventarioService inventarioService;

    @PostMapping("/ajuste")
    @PreAuthorize("hasAuthority('ALMACENES')")
    public ResponseEntity<?> registrarAjuste(@Valid @RequestBody RegistrarAjusteInventarioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inventarioService.registrarAjuste(request));
    }

    @GetMapping("/kardex")
    @PreAuthorize("hasAuthority('ALMACENES')")
    public ResponseEntity<?> consultarKardex(
            @RequestParam(required = false) UUID productoId,
            @RequestParam(required = false) UUID almacenId,
            @RequestParam(required = false) UUID documentoId,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta
    ) {
        return ResponseEntity.ok(
                inventarioService.listarKardexFiltrado(productoId, almacenId, documentoId, tipo, desde, hasta));
    }

    @GetMapping("/stock/almacen/{almacenId}")
    @PreAuthorize("hasAnyAuthority('ALMACENES', 'EMPRESA', 'COMPRAS', 'VENTAS', 'PRODUCTOS')")
    public ResponseEntity<?> stockPorAlmacen(@PathVariable UUID almacenId) {
        return ResponseEntity.ok(inventarioService.obtenerStockPorAlmacen(almacenId));
    }

    @GetMapping("/stock/producto/{productoId}")
    @PreAuthorize("hasAnyAuthority('ALMACENES', 'EMPRESA', 'COMPRAS', 'VENTAS', 'PRODUCTOS')")
    public ResponseEntity<?> stockPorProducto(@PathVariable UUID productoId) {
        return ResponseEntity.ok(inventarioService.obtenerStockPorProducto(productoId));
    }
}
