package com.bastard.isnotfound.controller.notificaciones;

import com.bastard.isnotfound.dto.notificaciones.request.EmitirNotificacionRequest;
import com.bastard.isnotfound.dto.seguridad.sesion.SesionAutenticada;
import com.bastard.isnotfound.service.notificaciones.NotificacionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/notificaciones")
@RequiredArgsConstructor
public class NotificacionController {

    private final NotificacionService notificacionService;

    @GetMapping("/misNotificaciones")
    @PreAuthorize("hasAuthority('NOTIFICACIONES')")
    public ResponseEntity<?> misNotificaciones(
            @AuthenticationPrincipal SesionAutenticada sesion,
            @RequestParam(required = false, defaultValue = "false") Boolean soloNoLeidas
    ) {
        return ResponseEntity.ok(notificacionService.listarPorUsuario(sesion.idUsuario(), soloNoLeidas));
    }

    @PatchMapping("/marcarLeida/{notificacionUsuarioId}")
    @PreAuthorize("hasAuthority('NOTIFICACIONES')")
    public ResponseEntity<?> marcarComoLeida(
            @PathVariable UUID notificacionUsuarioId,
            @AuthenticationPrincipal SesionAutenticada sesion) {
        notificacionService.marcarComoLeida(notificacionUsuarioId, sesion.idUsuario());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/marcarTodasLeidas")
    @PreAuthorize("hasAuthority('NOTIFICACIONES')")
    public ResponseEntity<?> marcarTodasComoLeidas(@AuthenticationPrincipal SesionAutenticada sesion) {
        notificacionService.marcarTodasComoLeidas(sesion.idUsuario());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/emitir")
    @PreAuthorize("hasAuthority('USUARIOS')")
    public ResponseEntity<?> emitirNotificacion(@Valid @RequestBody EmitirNotificacionRequest request) {
        notificacionService.emitirNotificacion(request);
        return ResponseEntity.noContent().build();
    }
}
