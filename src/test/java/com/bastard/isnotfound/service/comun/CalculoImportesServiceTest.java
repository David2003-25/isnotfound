package com.bastard.isnotfound.service.comun;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalculoImportesServiceTest {

    private final CalculoImportesService calculo = new CalculoImportesService();

    @Test
    void debeAplicarIgvSobreLaBaseConDescuento() {
        var linea = calculo.calcularLinea(BigDecimal.ONE, new BigDecimal("100"), new BigDecimal("10"),
                calculo.tasaPorAfeccion("10"));
        var documento = calculo.sumarDocumento(List.of(linea));

        assertThat(linea.base().neto()).isEqualByComparingTo("90.00");
        assertThat(linea.igv()).isEqualByComparingTo("16.20");
        assertThat(linea.total()).isEqualByComparingTo("106.20");
        assertThat(documento.subtotal()).isEqualByComparingTo("100.00");
        assertThat(documento.descuento()).isEqualByComparingTo("10.00");
        assertThat(documento.igv()).isEqualByComparingTo("16.20");
        assertThat(documento.total()).isEqualByComparingTo("106.20");
    }
}
