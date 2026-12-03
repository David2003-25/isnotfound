package com.bastard.isnotfound.controller.empresa;

import com.bastard.isnotfound.dto.empresa.request.ActualizarEmpresaRequest;
import com.bastard.isnotfound.service.empresa.EmpresaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/empresa")
@PreAuthorize("hasAuthority('EMPRESA')")
@RequiredArgsConstructor
public class EmpresaController {

    private final EmpresaService empresaService;

    @GetMapping
    public ResponseEntity<?> obtenerEmpresa() {
        return ResponseEntity.ok(empresaService.obtenerConfiguracionPrincipal());
    }

    @PatchMapping("/actualizar")
    public ResponseEntity<?> actualizarEmpresa(@Valid @RequestBody ActualizarEmpresaRequest request) {
        return ResponseEntity.ok(empresaService.actualizarEmpresa(request));
    }

    @PostMapping(value = "/logo", consumes = "multipart/form-data")
    public ResponseEntity<?> subirLogo(@RequestParam("logo") MultipartFile logo) {
        return ResponseEntity.ok(empresaService.subirLogo(logo));
    }
}
