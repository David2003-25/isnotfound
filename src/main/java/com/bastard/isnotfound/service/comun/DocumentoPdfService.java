package com.bastard.isnotfound.service.comun;

import com.bastard.isnotfound.dto.facturacion.response.ComprobanteResponse;
import com.bastard.isnotfound.dto.logistica.response.GuiaRemisionResponse;
import com.bastard.isnotfound.dto.ventas.response.ProformaResponse;
import com.bastard.isnotfound.exception.ReglaNegocioException;
import com.bastard.isnotfound.model.enums.FormaPago;
import com.bastard.isnotfound.model.enums.Moneda;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPRow;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class DocumentoPdfService {

    private static final Color LINEA_EXTERIOR = new Color(73, 73, 73);
    private static final Color LINEA_INTERIOR = new Color(128, 128, 128);
    private static final Color LINEA_CLARA = new Color(218, 218, 218);
    private static final float BORDE = .42f;
    private static final float DIVISION = .26f;
    private static final float MARGEN = 27;
    private static final float ANCHO = PageSize.A4.getWidth() - 2 * MARGEN;
    private static final float RELLENO = 4;
    private static final float ALTURA_NOTA = 290;
    private static final float ALTURA_GRE = 335;
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String PIE_ACADEMICO = "Uso académico · Emisión no enviada a SUNAT";
    private static final String PIE_PROFORMA = "Documento comercial. No constituye un comprobante de pago.";

    private static final Set<Integer> NUMERICAS_FACTURA = Set.of(0, 4, 5, 6);
    private static final Set<Integer> NUMERICAS_NOTA = Set.of(0, 3, 4);
    private static final Set<Integer> NUMERICAS_AJUSTE = Set.of(2, 3);
    private static final Set<Integer> NUMERICAS_GRE = Set.of(0, 3);
    private static final float ANCHO_IMPORTES = 222;

    private enum EstiloImportes { COMERCIAL, CREDITO, DEBITO }

    public record Emisor(String ruc, String razonSocial, String direccion, String ubicacion) {
        public Emisor(String ruc, String razonSocial, String direccion) {
            this(ruc, razonSocial, direccion, null);
        }
    }

    public record Referencia(String tipo, LocalDate fecha, String numero) {}

    public record Transporte(String placa, String dni, String conductor, String licencia,
                             String rucTransportista, String transportista) {}

    private record Linea(String codigo, String nombre, String unidad, BigDecimal cantidad,
                         BigDecimal precio, BigDecimal descuento, String afectacion, BigDecimal igv, BigDecimal total) {
        BigDecimal baseNeta() {
            return total.subtract(igv);
        }
    }

    @FunctionalInterface
    private interface Contenido {
        void escribir(Document documento, PdfWriter escritor);
    }

    public byte[] generarPdfComprobante(ComprobanteResponse comprobante) {
        return generarPdfComprobante(comprobante, null, null);
    }

    public byte[] generarPdfComprobante(ComprobanteResponse comprobante, String referencia) {
        return generarPdfComprobante(comprobante, new Referencia(null, null, referencia), null);
    }

    public byte[] generarPdfComprobante(ComprobanteResponse comprobante, Referencia referencia, FormaPago formaPago) {
        return pdf(PIE_ACADEMICO, comprobante.tipoDocumento(), (documento, escritor) -> {
            var emisor = new Emisor(comprobante.emisorRuc(), comprobante.emisorRazonSocial(), comprobante.emisorDireccion());
            LocalDate fechaDebito = "NOTA_DEBITO".equals(comprobante.tipoDocumento()) && comprobante.fechaEmision() != null
                    ? comprobante.fechaEmision().toLocalDate() : null;
            encabezado(documento, emisor, etiqueta(comprobante.tipoDocumento()), comprobante.numeroCompleto(), fechaDebito);
            List<Linea> lineas = comprobante.detalles() == null ? List.of() : comprobante.detalles().stream()
                    .map(d -> new Linea(d.codigoProducto(), d.nombreProducto(), d.unidadMedida(), d.cantidad(),
                            d.precioUnitario(), d.descuento(), d.tipoAfeccion(), d.igv(), d.total()))
                    .toList();
            switch (comprobante.tipoDocumento()) {
                case "NOTA_CREDITO" -> notaCredito(documento, escritor, comprobante, referencia, formaPago, lineas);
                case "NOTA_DEBITO" -> notaDebito(documento, escritor, comprobante, referencia, lineas);
                default -> factura(documento, escritor, comprobante, formaPago, lineas);
            }
        });
    }

    private void factura(Document documento, PdfWriter escritor, ComprobanteResponse factura, FormaPago formaPago,
                         List<Linea> lineas) {
        agregarCampos(documento, 112,
                "Fecha de emisión", fecha(factura.fechaEmision() == null ? null : factura.fechaEmision().toLocalDate()),
                "Señor(es)", factura.receptorRazonSocial(),
                "RUC", factura.receptorRuc(),
                "Dirección del cliente", factura.receptorDireccion(),
                "Tipo de moneda", moneda(factura.moneda()),
                "Forma de pago", formaPago == null ? null : etiqueta(formaPago.name()));
        PdfPTable cierre = cierreComercial(lineas, factura.subtotal(), factura.descuento(), factura.igv(),
                factura.importeTotal(), factura.moneda(), null, factura.observaciones(), EstiloImportes.COMERCIAL);
        agregarDetalleConCierre(documento, escritor, tablaComercial(lineas), cierre);
    }

    private void notaCredito(Document documento, PdfWriter escritor, ComprobanteResponse nota,
                             Referencia referencia, FormaPago formaPago, List<Linea> lineas) {
        PdfPTable recuadro = tablaAncho(ANCHO, 1, 1);
        recuadro.setSpacingAfter(8);
        recuadro.setKeepTogether(true);
        marco(recuadro, 5);
        float anchoInterior = ANCHO / 2 - 2 * RELLENO;
        recuadro.addCell(bloque(null, campos(anchoInterior, 59,
                "Cliente", nota.receptorRazonSocial(),
                "Dirección", nota.receptorDireccion(),
                "RUC", nota.receptorRuc())));
        recuadro.addCell(bloque("DOCUMENTO QUE MODIFICA", campos(anchoInterior, 75,
                "Denominación", referencia == null ? null : etiqueta(referencia.tipo()),
                "Fecha", referencia == null ? null : fecha(referencia.fecha()),
                "Número", referencia == null ? null : referencia.numero())));
        documento.add(recuadro);
        PdfPTable banda = tablaAncho(ANCHO, 1, 1, 1);
        marco(banda, 4);
        banda.setSpacingAfter(3);
        datoCentrado(banda, "Fecha de emisión", fecha(nota.fechaEmision() == null ? null : nota.fechaEmision().toLocalDate()));
        datoCentrado(banda, "Moneda", moneda(nota.moneda()));
        datoCentrado(banda, "Condición de pago", formaPago == null ? "-" : etiqueta(formaPago.name()));
        documento.add(banda);
        PdfPTable detalle = esAjusteMonetario(nota) ? tablaAjustes(lineas, true) : tablaNotaCantidad(lineas);
        PdfPTable cierre = cierreComercial(lineas, nota.subtotal(), nota.descuento(), nota.igv(), nota.importeTotal(),
                nota.moneda(), etiqueta(nota.motivo()), nota.observaciones(), EstiloImportes.CREDITO);
        agregarDetalleDocumental(documento, escritor, detalle, cierre, ALTURA_NOTA);
    }

    private void notaDebito(Document documento, PdfWriter escritor, ComprobanteResponse nota,
                            Referencia referencia, List<Linea> lineas) {
        documento.add(subtitulo("DOCUMENTO QUE MODIFICA"));
        PdfPTable referenciaEnmarcada = tablaAncho(ANCHO, 1);
        marco(referenciaEnmarcada, 0);
        referenciaEnmarcada.setSpacingAfter(6);
        referenciaEnmarcada.addCell(bloque(null, campos(ANCHO - 2 * RELLENO, 100, true,
                "Factura referenciada", referencia == null ? null : referencia.numero(),
                "Cliente", nota.receptorRazonSocial(),
                "RUC", nota.receptorRuc(),
                "Moneda", moneda(nota.moneda()),
                "Motivo o sustento", etiqueta(nota.motivo()))));
        documento.add(referenciaEnmarcada);
        PdfPTable cierre = cierreComercial(lineas, nota.subtotal(), nota.descuento(), nota.igv(), nota.importeTotal(),
                nota.moneda(), null, nota.observaciones(), EstiloImportes.DEBITO);
        agregarDetalleDocumental(documento, escritor, tablaAjustes(lineas, false), cierre, ALTURA_NOTA);
    }

    public byte[] generarPdfProforma(ProformaResponse proforma, Emisor emisor) {
        return generarPdfProforma(proforma, emisor, null, null);
    }

    public byte[] generarPdfProforma(ProformaResponse proforma, Emisor emisor, String ruc, String direccion) {
        return pdf(PIE_PROFORMA, "PROFORMA", (documento, escritor) -> {
            encabezado(documento, emisor, "PROFORMA", proforma.numeroCompleto(), null);
            agregarCampos(documento, 112,
                    "Fecha de emisión", fecha(proforma.fechaProforma()),
                    "Fecha de vencimiento", fecha(proforma.fechaVencimiento()),
                    "Cliente", proforma.clienteRazonSocial(),
                    "RUC", ruc,
                    "Dirección del cliente", direccion,
                    "Tipo de moneda", moneda(proforma.moneda()));
            List<Linea> lineas = proforma.detalles().stream()
                    .map(d -> new Linea(d.productoCodigo(), d.productoNombre(), d.unidadBase(), d.cantidad(),
                            d.precioUnitario(), d.descuento(), d.tipoAfeccion(), d.igv(), d.total()))
                    .toList();
            PdfPTable cierre = cierreComercial(lineas, proforma.subtotal(), proforma.descuento(), proforma.igv(),
                    proforma.importeTotal(), proforma.moneda(), null, proforma.observaciones(), EstiloImportes.COMERCIAL);
            agregarDetalleConCierre(documento, escritor, tablaComercial(lineas), cierre);
        });
    }

    public byte[] generarPdfGuiaRemision(GuiaRemisionResponse guia) {
        return generarPdfGuiaRemision(guia, new Emisor(null, null, null), null);
    }

    public byte[] generarPdfGuiaRemision(GuiaRemisionResponse guia, Emisor emisor, Transporte transporte) {
        return generarPdfGuiaRemision(guia, emisor, transporte, null);
    }

    public byte[] generarPdfGuiaRemision(GuiaRemisionResponse guia, Emisor emisor, Transporte transporte,
                                        String referencia) {
        return pdf(PIE_ACADEMICO, "GRE", (documento, escritor) -> {
            encabezado(documento, emisor, "GUÍA DE REMISIÓN REMITENTE", guia.numeroCompleto(), null);
            PdfPTable generales = tablaAncho(ANCHO, 1, 1);
            generales.setSpacingAfter(7);
            float anchoInterior = ANCHO / 2 - 2 * RELLENO;
            generales.addCell(bloque(null, campos(anchoInterior, 104,
                    "Fecha de inicio del traslado", fecha(guia.fechaInicioTraslado()),
                    "Destinatario", guia.destinatarioRazonSocial(),
                    "RUC del destinatario", guia.destinatarioRuc())));
            generales.addCell(bloque(null, campos(anchoInterior, 83,
                    "Punto de partida", guia.direccionPartida(),
                    "Punto de llegada", guia.direccionLlegada())));
            documento.add(generales);
            documento.add(subtitulo("Motivo de traslado"));
            documento.add(motivoTraslado(guia.motivoTraslado()));
            documento.add(subtitulo("DATOS DEL BIEN TRANSPORTADO"));
            PdfPTable detalle = tablaDetalle(new float[]{34, 75, 277, 76, 65}, NUMERICAS_GRE, true, 0,
                    "N.º", "Código", "Descripción", "Cantidad", "Unidad");
            detalle.setSpacingBefore(5);
            if (guia.detalles() != null) {
                int numero = 1;
                for (var producto : guia.detalles()) {
                    fila(detalle, NUMERICAS_GRE, false, String.valueOf(numero++), producto.codigoProducto(),
                            producto.nombreProducto(), cantidad(producto.cantidad()), producto.unidadMedida());
                }
            }
            PdfPTable cierre = cierreGuia(guia, transporte, referencia);
            agregarDetalleDocumental(documento, escritor, detalle, cierre, ALTURA_GRE);
        });
    }

    private byte[] pdf(String pie, String tipo, Contenido contenido) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4, MARGEN, MARGEN, 31, 40);
        try {
            PdfWriter escritor = PdfWriter.getInstance(documento, salida);
            escritor.setPageEvent(new PdfPageEventHelper() {
                @Override
                public void onEndPage(PdfWriter writer, Document pagina) {
                    PdfContentByte lienzo = writer.getDirectContent();
                    if ("FACTURA".equals(tipo) || "PROFORMA".equals(tipo)) {
                        trazarMarco(lienzo, pagina.left(), 16, pagina.right(), 34, 0);
                    } else if (!"GRE".equals(tipo)) {
                        lienzo.saveState();
                        lienzo.setLineWidth(DIVISION);
                        lienzo.setColorStroke(LINEA_EXTERIOR);
                        trazarLinea(lienzo, pagina.left(), 34, pagina.right(), 34);
                        lienzo.stroke();
                        lienzo.restoreState();
                    }
                    ColumnText.showTextAligned(lienzo, Element.ALIGN_CENTER,
                            new Phrase(pie, fuente(7.5f, false)), (pagina.left() + pagina.right()) / 2, 23, 0);
                    ColumnText.showTextAligned(lienzo, Element.ALIGN_RIGHT,
                            new Phrase("Página " + writer.getPageNumber(), fuente(7, false)), pagina.right() - 5, 23, 0);
                }
            });
            documento.open();
            try {
                contenido.escribir(documento, escritor);
            } finally {
                documento.close();
            }
            return salida.toByteArray();
        } catch (RuntimeException e) {
            throw new ReglaNegocioException("No se pudo generar el PDF: " + e.getMessage());
        }
    }

    private void encabezado(Document documento, Emisor emisor, String tipo, String numero, LocalDate fechaEmision) {
        boolean guia = tipo.startsWith("GUÍA");
        boolean centrado = guia || "NOTA DE CRÉDITO".equals(tipo);
        float anchoIdentificacion = guia ? 175 : 129;
        PdfPTable tabla = tablaAncho(ANCHO, ANCHO - anchoIdentificacion, anchoIdentificacion);
        tabla.setSpacingAfter(8);
        tabla.setKeepTogether(true);

        PdfPCell izquierda = celda();
        izquierda.setPaddingLeft(0);
        izquierda.setPaddingRight(15);
        izquierda.setVerticalAlignment(Element.ALIGN_MIDDLE);
        agregarLineaEmisor(izquierda, texto(emisor.razonSocial()), 16.5f, true, centrado);
        if (presente(emisor.direccion())) {
            agregarLineaEmisor(izquierda, emisor.direccion(), 8.5f, false, centrado);
        }
        if (presente(emisor.ubicacion())) {
            agregarLineaEmisor(izquierda, emisor.ubicacion(), 8.5f, false, centrado);
        }
        if (fechaEmision != null) {
            agregarLineaEmisor(izquierda, "Fecha de emisión: " + fecha(fechaEmision), 8.5f, false, centrado);
        }
        tabla.addCell(izquierda);

        PdfPCell derecha = celda();
        derecha.setCellEvent((celda, limite, lienzos) -> trazarMarco(lienzos[PdfPTable.LINECANVAS],
                limite.getLeft(), limite.getBottom(), limite.getRight(), limite.getTop(), centrado ? 5 : 0));
        derecha.setPadding(8);
        String ruc = "RUC: " + texto(emisor.ruc());
        ident(derecha, centrado ? ruc : tipo, centrado ? 8.5f : 10.5f);
        ident(derecha, centrado ? tipo : ruc, centrado ? 10.5f : 8.5f);
        ident(derecha, (guia ? "N.º " : "") + texto(numero), 10.5f);
        tabla.addCell(derecha);

        if (!centrado) {
            PdfPCell separador = celda();
            separador.setColspan(2);
            separador.setFixedHeight(8);
            separador.setCellEvent((celda, caja, lienzos) -> {
                PdfContentByte lienzo = lienzos[PdfPTable.LINECANVAS];
                lienzo.saveState();
                lienzo.setColorStroke(LINEA_EXTERIOR);
                lienzo.setLineWidth(DIVISION);
                trazarLinea(lienzo, caja.getLeft(), caja.getBottom(), caja.getRight(), caja.getBottom());
                lienzo.stroke();
                lienzo.restoreState();
            });
            tabla.addCell(separador);
        }
        documento.add(tabla);
    }

    private void agregarLineaEmisor(PdfPCell celda, String texto, float tamano, boolean negrita, boolean centrado) {
        Paragraph linea = parrafo(texto, tamano, negrita);
        if (centrado) {
            linea.setAlignment(Element.ALIGN_CENTER);
        }
        celda.addElement(linea);
    }

    private void ident(PdfPCell celda, String texto, float tamano) {
        Paragraph parrafo = parrafo(texto, tamano, true);
        parrafo.setAlignment(Element.ALIGN_CENTER);
        parrafo.setSpacingAfter(2);
        celda.addElement(parrafo);
    }

    private void agregarCampos(Document documento, float anchoEtiqueta, String... pares) {
        PdfPTable tabla = campos(ANCHO, anchoEtiqueta, true, pares);
        tabla.setSpacingAfter(9);
        documento.add(tabla);
    }

    private PdfPTable campos(float ancho, float anchoEtiqueta, String... pares) {
        return campos(ancho, anchoEtiqueta, false, pares);
    }

    private PdfPTable campos(float ancho, float anchoEtiqueta, boolean destacarValores, String... pares) {
        PdfPTable tabla = tablaAncho(ancho, anchoEtiqueta, 9, ancho - anchoEtiqueta - 9);
        for (int i = 0; i < pares.length; i += 2) {
            tabla.addCell(campo(pares[i], !destacarValores));
            tabla.addCell(campo(":", false));
            tabla.addCell(campo(texto(pares[i + 1]), destacarValores));
        }
        return tabla;
    }

    private PdfPCell campo(String valor, boolean negrita) {
        PdfPCell celda = new PdfPCell(new Phrase(valor, fuente(9, negrita)));
        celda.setBorder(PdfPCell.NO_BORDER);
        celda.setPaddingLeft(0);
        celda.setPaddingRight(2);
        celda.setPaddingTop(1);
        celda.setPaddingBottom(2);
        return celda;
    }

    private PdfPCell bloque(String titulo, PdfPTable campos) {
        PdfPCell celda = celda();
        if (titulo != null) {
            celda.addElement(subtitulo(titulo));
        }
        celda.addElement(campos);
        return celda;
    }

    private void datoCentrado(PdfPTable tabla, String etiqueta, String valor) {
        PdfPCell celda = celda();
        agregarLineaEmisor(celda, etiqueta, 8, true, true);
        agregarLineaEmisor(celda, valor, 8.5f, false, true);
        tabla.addCell(celda);
    }

    private PdfPTable tablaComercial(List<Linea> lineas) {
        PdfPTable tabla = tablaDetalle(new float[]{58, 46, 67, 167, 70, 55, 64}, NUMERICAS_FACTURA, false, 0,
                "Cantidad", "U.M.", "Código", "Descripción", "V. Unit.\n(sin IGV)", "Desc.", "Total");
        for (Linea linea : lineas) {
            fila(tabla, NUMERICAS_FACTURA, false, cantidad(linea.cantidad()), linea.unidad(), linea.codigo(),
                    linea.nombre(), precio(linea.precio()), importe(linea.descuento()), importe(linea.total()));
        }
        return tabla;
    }

    private PdfPTable tablaNotaCantidad(List<Linea> lineas) {
        PdfPTable tabla = tablaDetalle(new float[]{61, 56, 253, 80, 77}, NUMERICAS_NOTA, true, 4,
                "Cantidad", "U.M.", "Descripción", "V. Unit.\n(sin IGV)", "Importe");
        for (Linea linea : lineas) {
            fila(tabla, NUMERICAS_NOTA, false, cantidad(linea.cantidad()), linea.unidad(), linea.nombre(),
                    precio(linea.precio()), importe(linea.total()));
        }
        return tabla;
    }

    private PdfPTable tablaAjustes(List<Linea> lineas, boolean credito) {
        PdfPTable tabla = tablaDetalle(new float[]{76, 264, 87, 100}, NUMERICAS_AJUSTE, credito, credito ? 4 : 0,
                "Código", "Descripción", "Ajuste neto", "Importe total");
        for (Linea linea : lineas) {
            fila(tabla, NUMERICAS_AJUSTE, false, linea.codigo(), linea.nombre(), importe(linea.baseNeta()),
                    importe(linea.total()));
        }
        return tabla;
    }

    private boolean esAjusteMonetario(ComprobanteResponse comprobante) {
        return "DESCUENTO".equals(comprobante.motivo()) || "CORRECCION_PRECIO".equals(comprobante.motivo());
    }

    private void agregarDetalleDocumental(Document documento, PdfWriter escritor, PdfPTable detalle,
                                           PdfPTable cierre, float alturaMinima) {
        float disponible = escritor.getVerticalPosition(true) - documento.bottom()
                - detalle.spacingBefore() - cierre.getTotalHeight() - cierre.spacingBefore() - 4;
        float alturaExtra = Math.min(alturaMinima, disponible) - detalle.getTotalHeight();
        if (alturaExtra > 0 && detalle.getRows().size() > detalle.getHeaderRows()) {
            // La última línea registrada conserva su texto arriba y prolonga las divisiones de la tabla.
            var ultima = detalle.getRows().getLast();
            float alturaLinea = ultima.getMaxHeights() + alturaExtra;
            for (PdfPCell celda : ultima.getCells()) {
                celda.setMinimumHeight(alturaLinea);
            }
            detalle.calculateHeights(true);
        }
        agregarDetalleConCierre(documento, escritor, detalle, cierre);
    }

    private void agregarDetalleConCierre(Document documento, PdfWriter escritor, PdfPTable detalle, PdfPTable cierre) {
        float alturaCierre = cierre.getTotalHeight() + cierre.spacingBefore();
        float inicio = escritor.getVerticalPosition(true);
        int cabeceras = detalle.getHeaderRows();
        int filas = detalle.size() - cabeceras;

        if (filas > 0 && detalle.getTotalHeight() + detalle.spacingBefore() + alturaCierre > inicio - documento.bottom()
                && !cierreCabeEnUltimaPagina(documento, detalle, inicio, alturaCierre)) {
            float alturaUltimaFila = detalle.getRowHeight(detalle.size() - 1);
            if (detalle.getHeaderHeight() + alturaUltimaFila + alturaCierre <= documento.top() - documento.bottom()) {
                PdfPTable ultimoDetalle = PdfPTable.shallowCopy(detalle);
                for (int i = 0; i < cabeceras; i++) {
                    ultimoDetalle.getRows().add(new PdfPRow(detalle.getRow(i)));
                }
                ultimoDetalle.getRows().add(new PdfPRow(detalle.getRows().getLast()));
                ultimoDetalle.calculateHeights(true);
                if (filas > 1) {
                    detalle.deleteLastRow();
                    documento.add(detalle);
                }
                documento.newPage();
                documento.add(ultimoDetalle);
                documento.add(cierre);
                return;
            }
        }
        documento.add(detalle);
        documento.add(cierre);
    }

    private boolean cierreCabeEnUltimaPagina(Document documento, PdfPTable detalle, float inicio, float alturaCierre) {
        ColumnText simulacion = new ColumnText(null);
        simulacion.addElement(new PdfPTable(detalle));
        simulacion.setSimpleColumn(documento.left(), documento.bottom(), documento.right(), inicio);
        while (ColumnText.hasMoreText(simulacion.go(true))) {
            simulacion.setSimpleColumn(documento.left(), documento.bottom(), documento.right(), documento.top());
        }
        return simulacion.getYLine() - documento.bottom() >= alturaCierre;
    }

    private PdfPTable cierreComercial(List<Linea> lineas, BigDecimal subtotal, BigDecimal descuento, BigDecimal igv,
                                       BigDecimal total, Moneda moneda, String motivo, String observacion,
                                       EstiloImportes estilo) {
        PdfPTable exterior = tablaAncho(ANCHO, ANCHO - ANCHO_IMPORTES, ANCHO_IMPORTES);
        exterior.setSpacingBefore(8);
        exterior.setKeepTogether(true);
        PdfPCell izquierda = celda();
        izquierda.setPaddingLeft(0);
        izquierda.setPaddingRight(14);
        if (estilo != EstiloImportes.CREDITO) {
            izquierda.setVerticalAlignment(Element.ALIGN_BOTTOM);
        }
        if (total != null && moneda != null) {
            izquierda.addElement(parrafo("SON: " + ImporteEnLetras.convertir(total, moneda.name()), 9, true));
        }
        agregarTexto(izquierda, "Motivo de emisión", motivo);
        agregarTexto(izquierda, "Observaciones", observacion);
        exterior.addCell(izquierda);
        PdfPCell derecha = new PdfPCell(importes(lineas, subtotal, descuento, igv, total, moneda, estilo));
        derecha.setBorder(PdfPCell.NO_BORDER);
        exterior.addCell(derecha);
        return exterior;
    }

    private PdfPTable importes(List<Linea> lineas, BigDecimal subtotal, BigDecimal descuento, BigDecimal igv,
                                 BigDecimal total, Moneda moneda, EstiloImportes estilo) {
        BigDecimal gravadas = BigDecimal.ZERO;
        BigDecimal exoneradas = BigDecimal.ZERO;
        BigDecimal inafectas = BigDecimal.ZERO;
        for (Linea linea : lineas) {
            String codigo = linea.afectacion() == null ? "" : linea.afectacion().trim();
            switch (codigo) {
                case "10" -> gravadas = gravadas.add(linea.baseNeta());
                case "20" -> exoneradas = exoneradas.add(linea.baseNeta());
                case "30" -> inafectas = inafectas.add(linea.baseNeta());
                default -> { /* La línea conserva su total registrado. */ }
            }
        }

        PdfPTable tabla = tablaAncho(ANCHO_IMPORTES, 132, 90);
        switch (estilo) {
            case COMERCIAL -> {
                marco(tabla, 0);
                importeFila(tabla, "Subtotal:", subtotal, moneda, estilo, false);
                importeFila(tabla, "Descuentos:", descuento, moneda, estilo, false);
                importeFila(tabla, "Operaciones gravadas:", gravadas, moneda, estilo, false);
                importeFila(tabla, "Operaciones exoneradas:", exoneradas, moneda, estilo, false);
                importeFila(tabla, "Operaciones inafectas:", inafectas, moneda, estilo, false);
            }
            case CREDITO -> {
                importeSiAplica(tabla, "Descuentos:", descuento, moneda, estilo);
                importeSiAplica(tabla, "Operaciones gravadas:", gravadas, moneda, estilo);
                importeSiAplica(tabla, "Operaciones exoneradas:", exoneradas, moneda, estilo);
                importeSiAplica(tabla, "Operaciones inafectas:", inafectas, moneda, estilo);
            }
            case DEBITO -> {
                importeSiAplica(tabla, "Base gravada:", gravadas, moneda, estilo);
                importeSiAplica(tabla, "Base exonerada:", exoneradas, moneda, estilo);
                importeSiAplica(tabla, "Base inafecta:", inafectas, moneda, estilo);
            }
        }
        importeFila(tabla, "IGV:", igv, moneda, estilo, false);
        importeFila(tabla, "Importe total:", total, moneda, estilo, true);
        return tabla;
    }

    private void importeSiAplica(PdfPTable tabla, String nombre, BigDecimal valor, Moneda moneda, EstiloImportes estilo) {
        if (valor != null && valor.signum() != 0) {
            importeFila(tabla, nombre, valor, moneda, estilo, false);
        }
    }

    private void importeFila(PdfPTable tabla, String nombre, BigDecimal valor, Moneda moneda, EstiloImportes estilo,
                             boolean total) {
        PdfPCell etiqueta = celdaTexto(nombre, total);
        String textoImporte = importeConMoneda(valor, moneda);
        Font fuenteImporte = fuente(8.5f, total);
        ajustarAnchoNumerico(fuenteImporte, textoImporte, tabla.getAbsoluteWidths()[1] - 2 * RELLENO - 3);
        PdfPCell importe = celda();
        importe.setPhrase(new Phrase(textoImporte, fuenteImporte));
        importe.setHorizontalAlignment(Element.ALIGN_RIGHT);
        if (estilo == EstiloImportes.DEBITO || (estilo == EstiloImportes.COMERCIAL && !total)) {
            importe.setCellEvent((celda, caja, lienzos) -> {
                PdfContentByte lienzo = lienzos[PdfPTable.LINECANVAS];
                lienzo.saveState();
                lienzo.setLineWidth(DIVISION);
                lienzo.setColorStroke(LINEA_INTERIOR);
                lienzo.setColorFill(new Color(244, 244, 244));
                lienzo.rectangle(caja.getLeft() + 2, caja.getBottom() + 1.3f, caja.getWidth() - 5, caja.getHeight() - 2.6f);
                if (estilo == EstiloImportes.DEBITO) {
                    lienzo.fillStroke();
                } else {
                    lienzo.stroke();
                }
                lienzo.restoreState();
            });
        }
        if (total && estilo == EstiloImportes.CREDITO) {
            for (PdfPCell celda : List.of(etiqueta, importe)) {
                celda.setBorder(PdfPCell.TOP);
                celda.setBorderWidth(DIVISION);
                celda.setBorderColor(LINEA_EXTERIOR);
            }
        }
        tabla.addCell(etiqueta);
        tabla.addCell(importe);
    }

    private PdfPTable motivoTraslado(String motivo) {
        PdfPTable tabla = tablaAncho(ANCHO, 62, ANCHO - 62);
        tabla.setSpacingBefore(3);
        tabla.setSpacingAfter(7);
        tabla.setKeepTogether(true);
        marco(tabla, 0);
        tabla.addCell(celdaTexto(opcion("VENTA".equals(motivo), "Venta"), false));
        tabla.addCell(celdaTexto(opcion("TRASLADO_INTERNO".equals(motivo), "Traslado entre establecimientos"), false));
        return tabla;
    }

    private String opcion(boolean seleccionada, String etiqueta) {
        return (seleccionada ? "[X] " : "[ ] ") + etiqueta;
    }

    private PdfPTable cierreGuia(GuiaRemisionResponse guia, Transporte transporte, String referencia) {
        float anchoFirma = 180;
        PdfPTable cierre = tablaAncho(ANCHO, 1);
        cierre.setSpacingBefore(8);
        cierre.setKeepTogether(true);

        PdfPCell datos = celda();
        datos.setPadding(0);
        float anchoInterior = ANCHO / 2 - 2 * RELLENO;
        if (transporte != null && "PRIVADO".equals(guia.modalidadTransporte())) {
            datos.addElement(subtitulo("UNIDAD DE TRANSPORTE Y CONDUCTOR"));
            PdfPTable identificacion = tablaAncho(ANCHO, 1, 1);
            marco(identificacion, 0);
            identificacion.addCell(bloque(null, campos(anchoInterior, 96,
                    "Placa del vehículo", transporte.placa(),
                    "DNI del conductor", transporte.dni())));
            identificacion.addCell(bloque(null, campos(anchoInterior, 96,
                    "Modalidad", "Privado",
                    "Licencia de conducir", transporte.licencia(),
                    "Nombre del conductor", transporte.conductor())));
            datos.addElement(identificacion);
        } else if (transporte != null && "PUBLICO".equals(guia.modalidadTransporte())) {
            datos.addElement(subtitulo("TRANSPORTISTA"));
            PdfPTable identificacion = tablaAncho(ANCHO, 1, 1);
            marco(identificacion, 0);
            identificacion.addCell(bloque(null, campos(anchoInterior, 96,
                    "Modalidad", "Público",
                    "RUC del transportista", transporte.rucTransportista())));
            identificacion.addCell(bloque(null, campos(anchoInterior, 60, "Razón social", transporte.transportista())));
            datos.addElement(identificacion);
        }
        if (presente(guia.observaciones()) || presente(referencia)) {
            PdfPTable observaciones = tablaAncho(ANCHO, 1);
            observaciones.setSpacingBefore(5);
            marco(observaciones, 0);
            PdfPCell contenido = celda();
            if (presente(guia.observaciones())) {
                contenido.addElement(parrafo("Observaciones: " + guia.observaciones(), 8.5f, false));
            }
            if (presente(referencia)) {
                contenido.addElement(parrafo("Documento de referencia: " + referencia, 8.5f, false));
            }
            observaciones.addCell(contenido);
            datos.addElement(observaciones);
        }
        cierre.addCell(datos);

        PdfPTable conformidad = tablaAncho(anchoFirma, 1);
        marco(conformidad, 5);
        conformidad.setHorizontalAlignment(Element.ALIGN_RIGHT);
        conformidad.setSpacingBefore(6);
        PdfPCell firma = celdaTexto("Firma de conformidad", false);
        firma.setHorizontalAlignment(Element.ALIGN_CENTER);
        firma.setVerticalAlignment(Element.ALIGN_BOTTOM);
        firma.setMinimumHeight(34);
        conformidad.addCell(firma);
        PdfPCell nombre = celda();
        nombre.setBorder(PdfPCell.TOP);
        nombre.setBorderWidth(DIVISION);
        nombre.setBorderColor(LINEA_EXTERIOR);
        nombre.addElement(parrafo("Nombre:", 8.5f, false));
        nombre.addElement(parrafo("DNI:", 8.5f, false));
        conformidad.addCell(nombre);
        PdfPCell derecha = celda();
        derecha.setPadding(0);
        derecha.addElement(conformidad);
        cierre.addCell(derecha);
        return cierre;
    }

    private void agregarTexto(PdfPCell celda, String titulo, String valor) {
        if (presente(valor)) {
            Paragraph parrafo = parrafo(titulo + ": " + valor, 9, false);
            parrafo.setSpacingBefore(6);
            celda.addElement(parrafo);
        }
    }

    private Paragraph subtitulo(String texto) {
        Paragraph parrafo = parrafo(texto, 9, true);
        parrafo.setKeepTogether(true);
        parrafo.setSpacingAfter(3);
        return parrafo;
    }

    private Paragraph parrafo(String texto, float tamano, boolean negrita) {
        return new Paragraph(tamano + 2, texto, fuente(tamano, negrita));
    }

    private PdfPTable tablaAncho(float ancho, float... columnas) {
        PdfPTable tabla = new PdfPTable(columnas);
        tabla.setTotalWidth(ancho);
        tabla.setLockedWidth(true);
        return tabla;
    }

    private PdfPTable tablaDetalle(float[] columnas, Set<Integer> numericas, boolean divisiones, float radio,
                                   String... titulos) {
        PdfPTable tabla = tablaAncho(ANCHO, columnas);
        tabla.setHeaderRows(1);
        tabla.setHeadersInEvent(true);
        fila(tabla, numericas, true, titulos);
        tabla.setTableEvent((t, anchos, alturas, cabeceras, inicio, lienzos) -> {
            PdfContentByte lienzo = lienzos[PdfPTable.LINECANVAS];
            float[] columnasPagina = anchos[0];
            float izquierda = columnasPagina[0];
            float derecha = columnasPagina[columnasPagina.length - 1];
            float techo = alturas[0];
            float base = alturas[alturas.length - 1];
            lienzo.saveState();
            lienzo.setColorStroke(divisiones ? LINEA_INTERIOR : LINEA_CLARA);
            lienzo.setLineWidth(DIVISION);
            for (int i = 1; i < alturas.length - 1; i++) {
                trazarLinea(lienzo, izquierda, alturas[i], derecha, alturas[i]);
            }
            if (divisiones) {
                for (int i = 1; i < columnasPagina.length - 1; i++) {
                    trazarLinea(lienzo, columnasPagina[i], techo, columnasPagina[i], base);
                }
            }
            lienzo.stroke();
            lienzo.restoreState();
            trazarMarco(lienzo, izquierda, base, derecha, techo, radio);
        });
        return tabla;
    }

    private void marco(PdfPTable tabla, float radio) {
        tabla.setTableEvent((t, anchos, alturas, cabeceras, inicio, lienzos) -> {
            float[] columnas = anchos[0];
            trazarMarco(lienzos[PdfPTable.LINECANVAS], columnas[0], alturas[alturas.length - 1],
                    columnas[columnas.length - 1], alturas[0], radio);
        });
    }

    private void trazarMarco(PdfContentByte lienzo, float izquierda, float base, float derecha, float techo, float radio) {
        lienzo.saveState();
        lienzo.setLineWidth(BORDE);
        lienzo.setColorStroke(LINEA_EXTERIOR);
        if (radio > 0) {
            lienzo.roundRectangle(izquierda, base, derecha - izquierda, techo - base, radio);
        } else {
            lienzo.rectangle(izquierda, base, derecha - izquierda, techo - base);
        }
        lienzo.stroke();
        lienzo.restoreState();
    }

    private void trazarLinea(PdfContentByte lienzo, float x1, float y1, float x2, float y2) {
        lienzo.moveTo(x1, y1);
        lienzo.lineTo(x2, y2);
    }

    private void fila(PdfPTable tabla, Set<Integer> numericas, boolean destacada, String... valores) {
        float[] anchos = tabla.getAbsoluteWidths();
        for (int i = 0; i < valores.length; i++) {
            boolean numerica = numericas.contains(i);
            String valor = texto(valores[i]);
            Font fuente = fuente(8.5f, destacada);
            if (numerica && !valor.contains("\n")) {
                ajustarAnchoNumerico(fuente, valor, anchos[i] - 2 * RELLENO - 1);
            }
            PdfPCell celda = celda();
            celda.setPhrase(new Phrase(valor, fuente));
            celda.setLeading(10, 0);
            celda.setHorizontalAlignment(numerica ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            tabla.addCell(celda);
        }
    }

    private void ajustarAnchoNumerico(Font fuente, String valor, float disponible) {
        float anchoTexto = fuente.getCalculatedBaseFont(false).getWidthPoint(valor, fuente.getSize());
        if (anchoTexto > disponible) {
            fuente.setSize(fuente.getSize() * disponible / anchoTexto);
        }
    }

    private PdfPCell celdaTexto(String contenido, boolean negrita) {
        PdfPCell celda = celda();
        celda.setPhrase(new Phrase(contenido, fuente(8.5f, negrita)));
        return celda;
    }

    private PdfPCell celda() {
        PdfPCell celda = new PdfPCell();
        celda.setBorder(PdfPCell.NO_BORDER);
        celda.setPadding(RELLENO);
        celda.setVerticalAlignment(Element.ALIGN_TOP);
        return celda;
    }

    private Font fuente(float tamano, boolean negrita) {
        return FontFactory.getFont(negrita ? FontFactory.HELVETICA_BOLD : FontFactory.HELVETICA, tamano, Color.BLACK);
    }

    public static String ubicacionFiscal(String... componentes) {
        return Stream.of(componentes).filter(DocumentoPdfService::presente).map(String::trim)
                .distinct().collect(Collectors.joining(" - "));
    }

    private static boolean presente(String valor) {
        return valor != null && !valor.isBlank();
    }

    private String texto(String valor) {
        return presente(valor) ? valor : "-";
    }

    private String fecha(LocalDate valor) {
        return valor == null ? "-" : FECHA.format(valor);
    }

    private String precio(BigDecimal valor) {
        return valor == null ? "-" : valor.toPlainString();
    }

    private String cantidad(BigDecimal valor) {
        return valor == null ? "-" : valor.stripTrailingZeros().toPlainString();
    }

    private String importe(BigDecimal valor) {
        return valor == null ? "-" : valor.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String importeConMoneda(BigDecimal valor, Moneda moneda) {
        if (valor == null || moneda == null) {
            return importe(valor);
        }
        return (moneda == Moneda.USD ? "US$ " : "S/ ") + importe(valor);
    }

    private String moneda(Moneda moneda) {
        return moneda == null ? "-" : (moneda == Moneda.USD ? "DÓLARES (USD)" : "SOLES (PEN)");
    }

    private String etiqueta(String codigo) {
        return switch (texto(codigo)) {
            case "NOTA_CREDITO" -> "NOTA DE CRÉDITO";
            case "NOTA_DEBITO" -> "NOTA DE DÉBITO";
            case "ANULACION_OPERACION" -> "Anulación de operación";
            case "CANCELACION_PARCIAL" -> "Cancelación parcial";
            case "CORRECCION_PRECIO" -> "Corrección de precio";
            case "DESCUENTO" -> "Descuento";
            case "DEVOLUCION" -> "Devolución";
            case "CREDITO" -> "CRÉDITO";
            default -> texto(codigo).replace('_', ' ');
        };
    }
}
