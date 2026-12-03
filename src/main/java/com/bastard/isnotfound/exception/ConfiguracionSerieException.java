package com.bastard.isnotfound.exception;

/** La operación requiere completar o corregir la numeración de su sucursal. */
public class ConfiguracionSerieException extends RuntimeException {
    public ConfiguracionSerieException(String mensaje) { super(mensaje); }
}
