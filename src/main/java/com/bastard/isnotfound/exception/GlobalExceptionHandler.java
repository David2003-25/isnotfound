package com.bastard.isnotfound.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.bastard.isnotfound.dto.error.ErrorResponse;

@RestControllerAdvice
public class GlobalExceptionHandler {
    /*
     * No envía JWT o es inválido 401 Unauthorized
     * Tiene JWT válido, pero no tiene el módulo requerido 403 Forbidden
     * Intenta registrar un correo existente 409 Conflict
     * Busca un usuario inexistente 404 Not Found
     * Envía datos que no cumplen las validaciones 400 Bad Request
     */

    @ExceptionHandler(RecursoDuplicadoException.class)
    public ResponseEntity<ErrorResponse> recursoDuplicado(RecursoDuplicadoException ex) {
        ErrorResponse error = new ErrorResponse(409, ex.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error);
    }

    @ExceptionHandler(ConfiguracionSerieException.class)
    public ResponseEntity<ErrorResponse> configuracionSerie(ConfiguracionSerieException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse(409, ex.getMessage()));
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponse> recursoNoEncontrado(RecursoNoEncontradoException ex) {
        ErrorResponse error = new ErrorResponse(404, ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ResponseEntity<ErrorResponse> reglaNegocio(ReglaNegocioException ex) {
        ErrorResponse error = new ErrorResponse(400, ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> errorValidacion(MethodArgumentNotValidException ex) {
        String mensaje = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage()).findFirst()
                .orElse("Datos de solicitud invalidos");
        ErrorResponse error = new ErrorResponse(400, mensaje);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> errorLectura(
            HttpMessageNotReadableException ex) {

        ErrorResponse error = new ErrorResponse(400,
                "El cuerpo de la solicitud contiene datos inválidos o tiene un formato incorrecto");

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }
}
