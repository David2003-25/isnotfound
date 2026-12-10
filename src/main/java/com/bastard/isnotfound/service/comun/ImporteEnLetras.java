package com.bastard.isnotfound.service.comun;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Locale;

public final class ImporteEnLetras {

    private static final BigInteger MIL = BigInteger.valueOf(1_000);
    private static final BigInteger MILLON = BigInteger.valueOf(1_000_000);
    private static final BigInteger BILLON = BigInteger.valueOf(1_000_000_000_000L);
    private static final String[] UNIDADES = {
            "cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve",
            "diez", "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho",
            "diecinueve", "veinte", "veintiuno", "veintidós", "veintitrés", "veinticuatro", "veinticinco",
            "veintiséis", "veintisiete", "veintiocho", "veintinueve"
    };
    private static final String[] DECENAS = {
            "", "", "", "treinta", "cuarenta", "cincuenta", "sesenta", "setenta", "ochenta", "noventa"
    };
    private static final String[] CENTENAS = {
            "", "ciento", "doscientos", "trescientos", "cuatrocientos", "quinientos", "seiscientos",
            "setecientos", "ochocientos", "novecientos"
    };

    private ImporteEnLetras() {}

    public static String convertir(BigDecimal importe, String moneda) {
        BigDecimal redondeado = importe.setScale(2, RoundingMode.HALF_UP);
        BigDecimal absoluto = redondeado.abs();
        BigInteger entero = absoluto.toBigInteger();
        int centavos = absoluto.remainder(BigDecimal.ONE).movePointRight(2).intValueExact();
        boolean singular = entero.equals(BigInteger.ONE);
        String unidad = "USD".equals(moneda) ? (singular ? "dólar" : "dólares") : (singular ? "sol" : "soles");
        boolean millonesExactos = entero.signum() > 0 && entero.mod(MILLON).signum() == 0;
        String signo = redondeado.signum() < 0 ? "menos " : "";
        String fraccion = String.format(Locale.ROOT, " con %02d/100", centavos);
        String palabras = numero(entero);
        String texto = signo + (millonesExactos
                ? palabras + " de " + unidad + fraccion
                : palabras + fraccion + " " + unidad);
        return texto.toUpperCase(Locale.ROOT);
    }

    private static String numero(BigInteger entero) {
        if (entero.compareTo(MIL) < 0) {
            return menorDeMil(entero.intValueExact());
        }
        if (entero.compareTo(MILLON) < 0) {
            BigInteger[] partes = entero.divideAndRemainder(MIL);
            String miles = partes[0].equals(BigInteger.ONE) ? "mil" : apocopar(numero(partes[0])) + " mil";
            return miles + resto(partes[1]);
        }
        if (entero.compareTo(BILLON) < 0) {
            return escala(entero, MILLON, "millón", "millones");
        }
        return escala(entero, BILLON, "billón", "billones");
    }

    private static String escala(BigInteger entero, BigInteger escala, String singular, String plural) {
        BigInteger[] partes = entero.divideAndRemainder(escala);
        String magnitud = partes[0].equals(BigInteger.ONE) ? "un " + singular : apocopar(numero(partes[0])) + " " + plural;
        return magnitud + resto(partes[1]);
    }

    private static String resto(BigInteger entero) {
        return entero.signum() == 0 ? "" : " " + numero(entero);
    }

    private static String menorDeMil(int entero) {
        if (entero < 30) {
            return UNIDADES[entero];
        }
        if (entero < 100) {
            int unidad = entero % 10;
            return DECENAS[entero / 10] + (unidad == 0 ? "" : " y " + UNIDADES[unidad]);
        }
        if (entero == 100) {
            return "cien";
        }
        int resto = entero % 100;
        return CENTENAS[entero / 100] + (resto == 0 ? "" : " " + menorDeMil(resto));
    }

    private static String apocopar(String texto) {
        if (texto.endsWith("veintiuno")) {
            return texto.substring(0, texto.length() - "veintiuno".length()) + "veintiún";
        }
        if (texto.endsWith("uno")) {
            return texto.substring(0, texto.length() - "uno".length()) + "un";
        }
        return texto;
    }
}
