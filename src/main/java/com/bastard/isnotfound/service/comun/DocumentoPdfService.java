package com.bastard.isnotfound.service.comun;

import com.bastard.isnotfound.dto.facturacion.response.ComprobanteResponse;
import com.bastard.isnotfound.dto.facturacion.response.DetalleComprobanteResponse;
import com.bastard.isnotfound.dto.logistica.response.GuiaRemisionResponse;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

@Service
public class DocumentoPdfService {

    private static final DateTimeFormatter FECHA_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public byte[] generarPdfComprobante(ComprobanteResponse c) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font fontBanner = FontFactory.getFont(
                    FontFactory.HELVETICA_BOLD, 10, Color.RED);

            Font fontTitle = FontFactory.getFont(
                    FontFactory.HELVETICA_BOLD, 14, Color.BLACK);

            Font fontSub = FontFactory.getFont(
                    FontFactory.HELVETICA_BOLD, 10, Color.DARK_GRAY);

            Font fontBody = FontFactory.getFont(
                    FontFactory.HELVETICA, 9, Color.BLACK);

            // Aviso de documento simulado
            Paragraph banner = new Paragraph(
                    "DOCUMENTO SIMULADO - SIN VALIDEZ TRIBUTARIA",
                    fontBanner);

            banner.setAlignment(Element.ALIGN_CENTER);
            doc.add(banner);

            // Título del comprobante
            Paragraph titulo = new Paragraph(
                    c.tipoDocumento() + " " + c.numeroCompleto(),
                    fontTitle);

            titulo.setAlignment(Element.ALIGN_CENTER);
            titulo.setSpacingBefore(6);
            titulo.setSpacingAfter(10);
            doc.add(titulo);

            // Información del emisor
            doc.add(new Paragraph(
                    "Emisor: " + safe(c.emisorRazonSocial())
                            + " (RUC: " + safe(c.emisorRuc()) + ")",
                    fontBody));

            doc.add(new Paragraph(
                    "Dirección Emisor: " + safe(c.emisorDireccion()),
                    fontBody));

            // Información del receptor
            doc.add(new Paragraph(
                    "Receptor: " + safe(c.receptorRazonSocial())
                            + " (RUC: " + safe(c.receptorRuc()) + ")",
                    fontBody));

            doc.add(new Paragraph(
                    "Dirección Receptor: " + safe(c.receptorDireccion()),
                    fontBody));

            doc.add(new Paragraph(
                    "Fecha Emisión: "
                            + (c.fechaEmision() != null
                                    ? c.fechaEmision().format(FECHA_FMT)
                                    : "-"),
                    fontBody));

            String moneda = c.moneda() != null
                    ? c.moneda().name()
                    : "PEN";

            doc.add(new Paragraph(
                    "Moneda: " + moneda,
                    fontBody));

            if (c.motivo() != null) {
                doc.add(new Paragraph(
                        "Motivo: " + c.motivo(),
                        fontBody));
            }

            doc.add(new Paragraph(" ", fontBody));

            // Acumuladores por afectación tributaria
            BigDecimal gravadas = BigDecimal.ZERO;
            BigDecimal exoneradas = BigDecimal.ZERO;
            BigDecimal inafectas = BigDecimal.ZERO;
            BigDecimal noClasificadas = BigDecimal.ZERO;

            // Tabla de productos
            PdfPTable table = new PdfPTable(6);

            table.setWidthPercentage(100);

            table.setWidths(new float[] {
                    1.2f, 3.0f, 0.9f, 1.2f, 1.4f, 1.2f
            });

            addHeader(
                    table,
                    fontSub,
                    "Código",
                    "Descripción",
                    "Cant.",
                    "P. Unit.",
                    "Afectación",
                    "Total");

            if (c.detalles() != null) {

                for (DetalleComprobanteResponse d : c.detalles()) {

                    String tipoAfeccion = d.tipoAfeccion() != null
                            ? d.tipoAfeccion().trim()
                            : "";

                    String nombreAfectacion = switch (tipoAfeccion) {
                        case "10" -> "Gravado";
                        case "20" -> "Exonerado";
                        case "30" -> "Inafecto";
                        default -> "Sin clasificar";
                    };

                    // Base neta histórica de la operación
                    BigDecimal base = d.total().subtract(d.igv());

                    switch (tipoAfeccion) {
                        case "10" -> gravadas = gravadas.add(base);

                        case "20" -> exoneradas = exoneradas.add(base);

                        case "30" -> inafectas = inafectas.add(base);

                        default -> noClasificadas = noClasificadas.add(base);
                    }

                    table.addCell(new Phrase(
                            safe(d.codigoProducto()),
                            fontBody));

                    table.addCell(new Phrase(
                            safe(d.nombreProducto()),
                            fontBody));

                    table.addCell(new Phrase(
                            String.valueOf(d.cantidad()),
                            fontBody));

                    table.addCell(new Phrase(
                            String.valueOf(d.precioUnitario()),
                            fontBody));

                    table.addCell(new Phrase(
                            nombreAfectacion,
                            fontBody));

                    table.addCell(new Phrase(
                            String.valueOf(d.total()),
                            fontBody));
                }
            }

            doc.add(table);

            // Resumen económico y tributario
            doc.add(new Paragraph(" ", fontBody));

            doc.add(new Paragraph(
                    "Subtotal: " + c.subtotal(),
                    fontBody));

            doc.add(new Paragraph(
                    "Descuento: " + c.descuento(),
                    fontBody));

            doc.add(new Paragraph(
                    "Operaciones gravadas: " + gravadas,
                    fontBody));

            doc.add(new Paragraph(
                    "Operaciones exoneradas: " + exoneradas,
                    fontBody));

            doc.add(new Paragraph(
                    "Operaciones inafectas: " + inafectas,
                    fontBody));

            // Compatibilidad con comprobantes históricos
            if (noClasificadas.signum() != 0) {
                doc.add(new Paragraph(
                        "Operaciones sin clasificar: " + noClasificadas,
                        fontBody));
            }

            doc.add(new Paragraph(
                    "IGV: " + c.igv(),
                    fontBody));

            doc.add(new Paragraph(
                    "Otros Cargos: " + c.otrosCargos(),
                    fontBody));

            doc.add(new Paragraph(
                    "Importe Total: " + moneda + " " + c.importeTotal(),
                    fontSub));

            doc.close();

            return out.toByteArray();

        } catch (Exception ex) {

            throw new ReglaNegocioException(
                    "Error generando PDF simulado del comprobante: "
                            + ex.getMessage());
        }
    }

    public byte[] generarPdfGuiaRemision(GuiaRemisionResponse g) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font fontBanner = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.RED);
            Font fontTitle = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, Color.BLACK);
            Font fontSub = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.DARK_GRAY);
            Font fontBody = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);

            Paragraph banner = new Paragraph("DOCUMENTO SIMULADO - SIN VALIDEZ TRIBUTARIA", fontBanner);
            banner.setAlignment(Element.ALIGN_CENTER);
            doc.add(banner);

            Paragraph titulo = new Paragraph("GUÍA DE REMISIÓN " + g.numeroCompleto(), fontTitle);
            titulo.setAlignment(Element.ALIGN_CENTER);
            titulo.setSpacingBefore(6);
            titulo.setSpacingAfter(10);
            doc.add(titulo);

            doc.add(new Paragraph("Motivo de Traslado: " + safe(g.motivoTraslado()), fontBody));
            doc.add(new Paragraph("Modalidad Transporte: " + safe(g.modalidadTransporte()), fontBody));
            doc.add(new Paragraph(
                    "Fecha Emisión: " + (g.fechaEmision() != null ? g.fechaEmision().format(FECHA_FMT) : "-"),
                    fontBody));
            doc.add(new Paragraph("Fecha Inicio Traslado: " + g.fechaInicioTraslado(), fontBody));
            doc.add(new Paragraph("Punto de Partida: " + safe(g.direccionPartida()), fontBody));
            doc.add(new Paragraph("Punto de Llegada: " + safe(g.direccionLlegada()), fontBody));
            doc.add(new Paragraph(
                    "Destinatario: " + safe(g.destinatarioRazonSocial()) + " (RUC: " + safe(g.destinatarioRuc()) + ")",
                    fontBody));
            doc.add(new Paragraph(" ", fontBody));

            PdfPTable table = new PdfPTable(4);
            table.setWidthPercentage(100);
            table.setWidths(new float[] { 1.5f, 3.8f, 1.2f, 1.2f });
            addHeader(table, fontSub, "Código", "Producto", "Unidad", "Cantidad");

            if (g.detalles() != null) {
                for (var d : g.detalles()) {
                    table.addCell(new Phrase(safe(d.codigoProducto()), fontBody));
                    table.addCell(new Phrase(safe(d.nombreProducto()), fontBody));
                    table.addCell(new Phrase(safe(d.unidadMedida()), fontBody));
                    table.addCell(new Phrase(String.valueOf(d.cantidad()), fontBody));
                }
            }
            doc.add(table);
            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new ReglaNegocioException("Error generando PDF simulado de GRE: " + ex.getMessage());
        }
    }

    private void addHeader(PdfPTable table, Font font, String... headers) {
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, font));
            cell.setBackgroundColor(new Color(235, 238, 242));
            table.addCell(cell);
        }
    }

    private String safe(String val) {
        return val != null ? val : "-";
    }
}
