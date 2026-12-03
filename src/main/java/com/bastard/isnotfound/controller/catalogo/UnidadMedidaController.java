package com.bastard.isnotfound.controller.catalogo;

import com.bastard.isnotfound.dto.catalogo.request.ActualizarUnidadMedidaRequest;
import com.bastard.isnotfound.dto.catalogo.request.CrearUnidadMedidaRequest;
import com.bastard.isnotfound.service.catalogo.UnidadMedidaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/unidad-medida")
@RequiredArgsConstructor
public class UnidadMedidaController {

    private final UnidadMedidaService unidadMedidaService;

    @GetMapping("/listarTodo")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarUnidadesMedida() {
        return ResponseEntity.ok(unidadMedidaService.listarTodas());
    }

    @GetMapping("/listarActivas")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> listarUnidadesActivas() {
        return ResponseEntity.ok(unidadMedidaService.listarActivas());
    }

    @GetMapping("/buscar/{id}")
    @PreAuthorize("hasAnyAuthority('PRODUCTOS', 'COMPRAS', 'VENTAS', 'ALMACENES')")
    public ResponseEntity<?> consultaUnidadMedida(@PathVariable Integer id) {
        return ResponseEntity.ok(unidadMedidaService.obtenerPorId(id));
    }

    @PostMapping("/registrar")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> registrarUnidadMedida(@Valid @RequestBody CrearUnidadMedidaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(unidadMedidaService.crearUnidadMedida(request));
    }

    @PatchMapping("/actualizar")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> actualizarUnidadMedida(@Valid @RequestBody ActualizarUnidadMedidaRequest request) {
        return ResponseEntity.ok(unidadMedidaService.actualizarUnidadMedida(request));
    }

    @PatchMapping("/desactivar/{id}")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> desactivarUnidadMedida(@PathVariable Integer id) {
        unidadMedidaService.desactivarUnidadMedida(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/activar/{id}")
    @PreAuthorize("hasAuthority('PRODUCTOS')")
    public ResponseEntity<?> activarUnidadMedida(@PathVariable Integer id) {
        unidadMedidaService.reactivarUnidadMedida(id);
        return ResponseEntity.noContent().build();
    }
}
