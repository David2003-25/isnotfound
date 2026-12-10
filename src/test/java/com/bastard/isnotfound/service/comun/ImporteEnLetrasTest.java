package com.bastard.isnotfound.service.comun;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ImporteEnLetrasTest {

    @ParameterizedTest
    @CsvSource({
            "0, PEN, CERO CON 00/100 SOLES",
            "1, PEN, UNO CON 00/100 SOL",
            "21, PEN, VEINTIUNO CON 00/100 SOLES",
            "100, PEN, CIEN CON 00/100 SOLES",
            "318, PEN, TRESCIENTOS DIECIOCHO CON 00/100 SOLES",
            "1000, PEN, MIL CON 00/100 SOLES",
            "1000000, PEN, UN MILLÓN DE SOLES CON 00/100",
            "2000000.15, USD, DOS MILLONES DE DÓLARES CON 15/100",
            "1000001, PEN, UN MILLÓN UNO CON 00/100 SOLES",
            "1.09, USD, UNO CON 09/100 DÓLAR",
            "0.40, USD, CERO CON 40/100 DÓLARES",
            "-31.25, USD, MENOS TREINTA Y UNO CON 25/100 DÓLARES"
    })
    void escribeImportesConMonedaYCentavos(String monto, String moneda, String esperado) {
        assertThat(ImporteEnLetras.convertir(new BigDecimal(monto), moneda)).isEqualTo(esperado);
    }
}
