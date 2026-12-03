package com.bastard.isnotfound.service.comun;

import com.bastard.isnotfound.exception.ReglaNegocioException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
public class CalculoImportesService {

    public static final BigDecimal TASA_IGV = new BigDecimal("0.18");

    public record ImporteLinea(
            BigDecimal bruto,
            BigDecimal descuento,
            BigDecimal neto,
            BigDecimal igv,
            BigDecimal total
    ) {}

    public record ImportesDocumento(
            BigDecimal subtotal,
            BigDecimal descuento,
            BigDecimal igv,
            BigDecimal otrosCargos,
            BigDecimal total
    ) {}

    public BigDecimal validarTasaImpuesto(BigDecimal tasa) {
        if (tasa == null) {
            throw new ReglaNegocioException("La tasa de impuesto es obligatoria");
        }
        if (tasa.compareTo(BigDecimal.ZERO) != 0 && tasa.compareTo(TASA_IGV) != 0) {
            throw new ReglaNegocioException("La tasa de impuesto permitida es 0 o 0.18");
        }
        return tasa;
    }

    public BigDecimal tasaPorAfeccion(String tipoAfeccion) {
        if (tipoAfeccion == null || tipoAfeccion.isBlank()) {
            throw new ReglaNegocioException("El tipo de afectación es obligatorio");
        }
        String norm = tipoAfeccion.trim().toUpperCase();
        return switch (norm) {
            case "10", "GRAVADO" -> TASA_IGV;
            case "20", "30", "EXONERADO", "INAFECTO", "NO_GRAVADO" -> BigDecimal.ZERO;
            default -> throw new ReglaNegocioException("Tipo de afectación no válido: " + tipoAfeccion);
        };
    }

    public BigDecimal validarEscala(BigDecimal valor, int maxEscala, String campo) {
        if (valor == null) {
            return null;
        }
        BigDecimal normalizado = valor.stripTrailingZeros();
        int escalaEfectiva = Math.max(0, normalizado.scale());
        if (escalaEfectiva > maxEscala) {
            throw new ReglaNegocioException("El campo '" + campo + "' excede la escala máxima permitida de " + maxEscala + " decimales");
        }
        return valor;
    }

    public ImporteLinea calcularLinea(BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal descuento, BigDecimal tasa) {
        if (cantidad == null || cantidad.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReglaNegocioException("La cantidad debe ser mayor a cero");
        }
        validarEscala(cantidad, 3, "cantidad");
        if (precioUnitario == null || precioUnitario.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReglaNegocioException("El precio unitario no puede ser negativo");
        }
        validarEscala(precioUnitario, 4, "precioUnitario");
        if (descuento != null && descuento.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReglaNegocioException("El descuento no puede ser negativo");
        }
        validarEscala(descuento, 2, "descuento");
        BigDecimal desc = descuento != null ? descuento.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

        BigDecimal bruto = cantidad.multiply(precioUnitario).setScale(2, RoundingMode.HALF_UP);
        if (desc.compareTo(bruto) > 0) {
            throw new ReglaNegocioException("El descuento no puede superar el importe bruto de la línea");
        }
        BigDecimal neto = bruto.subtract(desc).setScale(2, RoundingMode.HALF_UP);
        BigDecimal igv = neto.multiply(tasa).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = neto.add(igv).setScale(2, RoundingMode.HALF_UP);

        return new ImporteLinea(bruto, desc, neto, igv, total);
    }

    public ImportesDocumento sumarDocumento(List<ImporteLinea> lineas, BigDecimal otrosCargos) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        BigDecimal igv = BigDecimal.ZERO;
        for (ImporteLinea l : lineas) {
            subtotal = subtotal.add(l.bruto());
            descuento = descuento.add(l.descuento());
            igv = igv.add(l.igv());
        }
        if (otrosCargos != null && otrosCargos.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReglaNegocioException("Los otros cargos no pueden ser negativos");
        }
        validarEscala(otrosCargos, 2, "otrosCargos");
        BigDecimal cargos = otrosCargos != null ? otrosCargos.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal total = subtotal.subtract(descuento).add(igv).add(cargos).setScale(2, RoundingMode.HALF_UP);
        return new ImportesDocumento(subtotal, descuento, igv, cargos, total);
    }
}
