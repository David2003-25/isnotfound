package com.bastard.isnotfound.service.comun;

import com.bastard.isnotfound.exception.RecursoDuplicadoException;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

public final class IdentificadoresComerciales {

    private IdentificadoresComerciales() {}

    public static String normalizarCodigo(String codigo) {
        String normalizado = codigo.trim().toUpperCase(Locale.ROOT);
        validarLongitud(normalizado, 8, "El código");
        return normalizado;
    }

    public static void validarLongitud(String valor, int maximo, String campo) {
        if (valor.isBlank() || valor.length() > maximo) {
            throw new ReglaNegocioException(campo + " debe contener entre 1 y " + maximo + " caracteres");
        }
    }

    public static void validarRuc(String ruc) {
        if (!ruc.matches("[0-9]{11}")) {
            throw new ReglaNegocioException("El RUC debe contener exactamente 11 dígitos");
        }
    }

    public static String detalleCambio(String campo, String anterior, String nuevo) {
        return Objects.equals(anterior, nuevo) ? "" : " | " + campo + " " + anterior + " -> " + nuevo;
    }

    public static <T> T guardar(Supplier<T> escritura, String mensajeDuplicado) {
        try {
            return escritura.get();
        } catch (DataIntegrityViolationException ex) {
            // El índice también arbitra escrituras que validaron antes del commit de otra transacción.
            if (ex.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw new RecursoDuplicadoException(mensajeDuplicado);
            }
            throw ex;
        }
    }
}
