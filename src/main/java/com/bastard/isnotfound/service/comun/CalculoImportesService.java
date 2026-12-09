package com.bastard.isnotfound.service.comun;

import com.bastard.isnotfound.exception.ReglaNegocioException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
public class CalculoImportesService {

    public static final BigDecimal TASA_IGV = new BigDecimal("0.18");

    public record ImporteNeto(
            BigDecimal bruto,
            BigDecimal descuento,
            BigDecimal neto
    ) {}

    public record ImporteLinea(
            ImporteNeto base,
            BigDecimal igv,
            BigDecimal total
    ) {}

    public record ImportesDocumentoNeto(
            BigDecimal subtotal,
            BigDecimal descuento,
            BigDecimal total
    ) {}

    public record ImportesDocumento(
            BigDecimal subtotal,
            BigDecimal descuento,
            BigDecimal igv,
            BigDecimal total
    ) {}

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

    public ImporteNeto calcularLineaNeta(BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal descuento) {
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
        return new ImporteNeto(bruto, desc, neto);
    }

    public ImporteLinea calcularLinea(BigDecimal cantidad, BigDecimal precioUnitario, BigDecimal descuento, BigDecimal tasa) {
        ImporteNeto base = calcularLineaNeta(cantidad, precioUnitario, descuento);
        BigDecimal igv = base.neto().multiply(tasa).setScale(2, RoundingMode.HALF_UP);
        return new ImporteLinea(base, igv, base.neto().add(igv));
    }

    public ImportesDocumentoNeto sumarDocumentoNeto(List<ImporteNeto> lineas) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal descuento = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (ImporteNeto linea : lineas) {
            subtotal = subtotal.add(linea.bruto());
            descuento = descuento.add(linea.descuento());
            total = total.add(linea.neto());
        }
        return new ImportesDocumentoNeto(subtotal, descuento, total.setScale(2, RoundingMode.HALF_UP));
    }

    public ImportesDocumento sumarDocumento(List<ImporteLinea> lineas) {
        ImportesDocumentoNeto base = sumarDocumentoNeto(lineas.stream().map(ImporteLinea::base).toList());
        BigDecimal igv = lineas.stream().map(ImporteLinea::igv).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ImportesDocumento(base.subtotal(), base.descuento(), igv, base.total().add(igv));
    }
}
