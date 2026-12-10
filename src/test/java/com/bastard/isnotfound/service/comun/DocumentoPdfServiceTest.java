package com.bastard.isnotfound.service.comun;

import com.bastard.isnotfound.dto.facturacion.response.ComprobanteResponse;
import com.bastard.isnotfound.dto.facturacion.response.DetalleComprobanteResponse;
import com.bastard.isnotfound.dto.logistica.response.GuiaRemisionResponse;
import com.bastard.isnotfound.model.enums.Moneda;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.PdfName;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentoPdfServiceTest {

    @Test
    void notasYGuiasExtensasRepitenColumnasYConservanElCierreEnLaUltimaPagina() throws Exception {
        var servicio = new DocumentoPdfService();
        var fecha = LocalDateTime.of(2026, 12, 1, 10, 30);
        String nombre = "Válvula hidráulica de precisión para operación industrial y revisión en taller";
        var codigos = IntStream.rangeClosed(1, 100).mapToObj(i -> "ART%03d".formatted(i)).toList();
        var detallesNota = codigos.stream().map(codigo -> new DetalleComprobanteResponse(null, null, null,
                codigo, nombre, "Unidad", BigDecimal.ZERO, new BigDecimal("20.0000"), BigDecimal.ZERO,
                "10", new BigDecimal("3.60"), new BigDecimal("23.60"))).toList();
        var nota = new ComprobanteResponse(null, "NOTA_DEBITO", "FD01-000123", null, 123L, null, null, fecha,
                Moneda.PEN, new BigDecimal("2000.00"), BigDecimal.ZERO, new BigDecimal("360.00"),
                new BigDecimal("2360.00"), "CORRECCION_PRECIO", null, "20123456789", "Emisor",
                "Dirección fiscal", "20987654321", "Cliente", null, null, detallesNota);
        byte[] notaPdf = servicio.generarPdfComprobante(nota,
                new DocumentoPdfService.Referencia("FACTURA", fecha.toLocalDate(), "F001-000050"), null);
        comprobarPaginacion(notaPdf, codigos, "Ajuste neto", "S/ 2360.00");

        var bienes = codigos.stream().map(codigo -> new GuiaRemisionResponse.DetalleGreResponse(null,
                null, null, codigo, nombre, "Unidad", BigDecimal.ONE)).toList();
        var guia = new GuiaRemisionResponse(null, "T001-000052", null, 52L, null, null, null, "VENTA",
                fecha, fecha.toLocalDate(), "PRIVADO", "Punto de origen", "Punto de destino",
                "20987654321", "Cliente", null, bienes);
        byte[] guiaPdf = servicio.generarPdfGuiaRemision(guia, new DocumentoPdfService.Emisor("20123456789",
                "Emisor", "Dirección fiscal"), null, "Venta V001-000052");
        comprobarPaginacion(guiaPdf, codigos, "Cantidad", "Firma de conformidad");
    }

    private void comprobarPaginacion(byte[] pdf, List<String> codigos, String encabezado, String cierre) throws Exception {
        PdfReader lector = new PdfReader(pdf);
        try {
            assertThat(lector.getNumberOfPages()).isGreaterThan(1);
            PdfTextExtractor extractor = new PdfTextExtractor(lector);
            var encontrados = new ArrayList<String>();
            Pattern codigo = Pattern.compile("ART\\d{3}");
            for (int pagina = 1; pagina <= lector.getNumberOfPages(); pagina++) {
                String contenido = extractor.getTextFromPage(pagina).replaceAll("\\s+", " ");
                assertThat(contenido).contains("Descripción", encabezado, "Página " + pagina);
                codigo.matcher(contenido).results().forEach(resultado -> encontrados.add(resultado.group()));
                if (pagina == lector.getNumberOfPages()) {
                    assertThat(contenido).contains(cierre);
                } else {
                    assertThat(contenido).doesNotContain(cierre);
                }
            }
            assertThat(encontrados).containsExactlyElementsOf(codigos);
        } finally {
            lector.close();
        }
    }

    @Test
    void conservaLosDigitosDeUnPrecioUnitarioDePrecisionMaxima() throws Exception {
        BigDecimal precio = new BigDecimal("99999999999999.9999");
        BigDecimal total = new BigDecimal("100000000000000.00");
        var detalle = new DetalleComprobanteResponse(null, null, null, "ART001", "Producto de prueba",
                "Unidad", BigDecimal.ONE, precio, BigDecimal.ZERO, "20", BigDecimal.ZERO, total);
        var factura = new ComprobanteResponse(null, "FACTURA", "F001-000124", null, 124L, null, null,
                LocalDateTime.of(2026, 12, 1, 10, 30), Moneda.USD, total, BigDecimal.ZERO, BigDecimal.ZERO,
                total, null, null, "20123456789", "Emisor", "Dirección fiscal",
                "20987654321", "Cliente", null, null, List.of(detalle));
        PdfReader reader = new PdfReader(new DocumentoPdfService().generarPdfComprobante(factura));
        try {
            String texto = new PdfTextExtractor(reader).getTextFromPage(1);
            assertThat(texto).contains(precio.toPlainString(), "US$ " + total.toPlainString());
            String trazos = new String(reader.getPageContent(1), StandardCharsets.ISO_8859_1);
            assertThat(trazos).contains("0.42 w", "0.26 w").doesNotContain("0.55 w");
        } finally {
            reader.close();
        }
    }

    @Test
    void facturaDeCienLineasRepiteEncabezadosYConservaImportesEnUsd() throws Exception {
        String producto = "Válvula hidráulica de precisión para operación industrial. Incluye componentes de acople "
                + "y sellado para mantenimiento en taller y montaje en estaciones de bombeo.";
        var detalles = IntStream.rangeClosed(1, 100)
                .mapToObj(i -> new DetalleComprobanteResponse(null, null, null, "ART%03d".formatted(i),
                        producto, "Unidad", BigDecimal.ONE, new BigDecimal("10.1234"), BigDecimal.ZERO,
                        "10", new BigDecimal("1.82"), new BigDecimal("11.94")))
                .toList();
        String emisor = "Compañía Peruana de Ingeniería y Distribución de Equipos Electromecánicos";
        var factura = new ComprobanteResponse(null, "FACTURA", "F001-000123", null, 123L, null, null,
                LocalDateTime.of(2026, 12, 1, 10, 30), Moneda.USD, new BigDecimal("1012.00"), BigDecimal.ZERO,
                new BigDecimal("182.00"), new BigDecimal("1194.00"), null, null, "20123456789",
                emisor, "Av. República del Perú 890", "20987654321", "Aleación Industrial del Callao", null, null, detalles);

        PdfReader reader = new PdfReader(new DocumentoPdfService().generarPdfComprobante(factura));
        try {
            assertThat(reader.getNumberOfPages()).isGreaterThan(2);
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder contenido = new StringBuilder();
            for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
                var tamanio = reader.getPageSize(pagina);
                assertThat(tamanio.getWidth()).isEqualTo(PageSize.A4.getWidth());
                assertThat(tamanio.getHeight()).isEqualTo(PageSize.A4.getHeight());
                assertThat(reader.getPageN(pagina).getAsDict(PdfName.RESOURCES).get(PdfName.XOBJECT)).isNull();
                String texto = extractor.getTextFromPage(pagina).replaceAll("\\s+", " ");
                assertThat(texto).contains("Uso académico · Emisión no enviada a SUNAT", "Página " + pagina);
                assertThat(texto).contains("ART", "Código", "Descripción", "V. Unit.", "(sin IGV)");
                if (pagina == reader.getNumberOfPages()) {
                    assertThat(texto).contains("ART100", "US$ 1194.00");
                }
                contenido.append(texto).append(' ');
            }
            String texto = contenido.toString();
            assertThat(Pattern.compile("ART\\d{3}").matcher(texto).results().map(resultado -> resultado.group()).toList())
                    .containsExactlyElementsOf(IntStream.rangeClosed(1, 100).mapToObj(i -> "ART%03d".formatted(i)).toList());
            assertThat(texto).contains(emisor, producto, "DÓLARES (USD)", "10.1234", "MIL CIENTO NOVENTA Y CUATRO CON 00/100 DÓLARES")
                    .containsPattern("Importe total:\\s*US\\$\\s*1194\\.00")
                    .doesNotContain("Otros cargos", "404", "DOCUMENTO SIMULADO", "Observaciones");
        } finally {
            reader.close();
        }
    }
}
