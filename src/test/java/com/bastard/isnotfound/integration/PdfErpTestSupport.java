package com.bastard.isnotfound.integration;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;

final class PdfErpTestSupport {

    private PdfErpTestSupport() {}

    static String textoPdf(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        try {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder texto = new StringBuilder();
            for (int pagina = 1; pagina <= reader.getNumberOfPages(); pagina++) {
                texto.append(extractor.getTextFromPage(pagina)).append(' ');
            }
            return texto.toString().replaceAll("\\s+", " ");
        } finally {
            reader.close();
        }
    }
}
