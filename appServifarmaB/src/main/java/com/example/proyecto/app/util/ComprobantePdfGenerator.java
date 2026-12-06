package com.example.proyecto.app.util;

import com.example.proyecto.app.entity.ComprobanteDetalle;
import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.Image;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.Rectangle;
import com.itextpdf.text.pdf.BarcodeQRCode;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfWriter;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Representación impresa del comprobante electrónico (RF33).
 *
 * <p>Cuando el proveedor es el simulado, el PDF se marca visiblemente como
 * "DOCUMENTO DE PRUEBA - SIN VALIDEZ FISCAL".</p>
 */
public final class ComprobantePdfGenerator {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final BaseColor GRIS = new BaseColor(235, 235, 235);
    private static final BaseColor ROJO = new BaseColor(200, 0, 0);

    private ComprobantePdfGenerator() {
    }

    public static byte[] generar(ComprobanteElectronico comprobante,
                                 List<ComprobanteDetalle> detalles,
                                 FormatoComprobantePdf formato) throws DocumentException {
        return switch (formato) {
            case TICKET_80MM -> generarTicket(comprobante, detalles);
            default -> generarA4(comprobante, detalles);
        };
    }

    private static byte[] generarA4(ComprobanteElectronico c, List<ComprobanteDetalle> detalles)
            throws DocumentException {
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfWriter.getInstance(document, out);
        document.open();

        Font normal = new Font(Font.FontFamily.HELVETICA, 9);
        Font negrita = new Font(Font.FontFamily.HELVETICA, 9, Font.BOLD);
        Font titulo = new Font(Font.FontFamily.HELVETICA, 14, Font.BOLD);

        if (esSimulado(c)) {
            Paragraph banner = new Paragraph("DOCUMENTO DE PRUEBA - SIN VALIDEZ FISCAL",
                    new Font(Font.FontFamily.HELVETICA, 12, Font.BOLD, ROJO));
            banner.setAlignment(Element.ALIGN_CENTER);
            document.add(banner);
            document.add(new Paragraph(" "));
        }

        document.add(new Paragraph(c.getTipo().getDescripcion().toUpperCase(), titulo));
        document.add(new Paragraph("RUC: " + texto(c.getEmisorRuc()), negrita));
        document.add(new Paragraph("Razón social: " + texto(c.getEmisorRazonSocial()), normal));
        document.add(new Paragraph("Dirección: " + texto(c.getEmisorDireccion()), normal));
        document.add(new Paragraph(" "));
        document.add(new Paragraph("Comprobante: " + texto(c.getNumeroCompleto()), negrita));
        document.add(new Paragraph("Fecha de emisión: "
                + (c.getFechaEmision() == null ? "" : c.getFechaEmision().format(FECHA_HORA)), normal));
        document.add(new Paragraph("Moneda: " + texto(c.getMoneda()), normal));
        agregarReferenciaNota(document, c, normal, negrita);
        document.add(new Paragraph(" "));

        document.add(new Paragraph("Cliente", negrita));
        document.add(new Paragraph("Documento: " + texto(c.getClienteTipoDocumento()) + " "
                + texto(c.getClienteNumeroDocumento()), normal));
        document.add(new Paragraph("Nombre: " + texto(c.getClienteNombre()), normal));
        if (c.getClienteDireccion() != null && !c.getClienteDireccion().isBlank()) {
            document.add(new Paragraph("Dirección: " + c.getClienteDireccion(), normal));
        }
        document.add(new Paragraph(" "));

        PdfPTable tabla = new PdfPTable(new float[]{0.7f, 3.6f, 1.1f, 1.3f, 1.3f});
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(6f);
        for (String encabezado : new String[]{"Ítem", "Descripción", "Cant.", "P. Unit.", "Total"}) {
            PdfPCell celda = new PdfPCell(new Phrase(encabezado,
                    new Font(Font.FontFamily.HELVETICA, 8, Font.BOLD)));
            celda.setBackgroundColor(GRIS);
            celda.setHorizontalAlignment(Element.ALIGN_CENTER);
            tabla.addCell(celda);
        }
        for (ComprobanteDetalle linea : detalles) {
            tabla.addCell(celda(texto(String.valueOf(linea.getItem())), normal, Element.ALIGN_CENTER));
            tabla.addCell(celda(texto(linea.getDescripcion()), normal, Element.ALIGN_LEFT));
            tabla.addCell(celda(cantidad(linea.getCantidad()), normal, Element.ALIGN_RIGHT));
            tabla.addCell(celda(soles(linea.getPrecioUnitario()), normal, Element.ALIGN_RIGHT));
            tabla.addCell(celda(soles(linea.getTotalLinea()), normal, Element.ALIGN_RIGHT));
        }
        document.add(tabla);

        PdfPTable totales = new PdfPTable(new float[]{3f, 1.6f});
        totales.setWidthPercentage(55);
        totales.setHorizontalAlignment(Element.ALIGN_RIGHT);
        agregarTotal(totales, "Op. gravada", c.getOpGravada(), normal);
        agregarTotal(totales, "Op. exonerada", c.getOpExonerada(), normal);
        agregarTotal(totales, "Op. inafecta", c.getOpInafecta(), normal);
        agregarTotal(totales, "IGV", c.getIgv(), normal);
        agregarTotal(totales, "Total", c.getTotal(), negrita);
        if (c.getVuelto() != null && c.getVuelto().compareTo(BigDecimal.ZERO) > 0) {
            agregarTotal(totales, "Vuelto", c.getVuelto(), normal);
        }
        document.add(totales);

        document.add(new Paragraph(" "));
        document.add(new Paragraph("Son: " + NumeroALetras.convertir(c.getTotal()), normal));
        document.add(new Paragraph("Forma de pago: " + texto(c.getFormaPago()), normal));
        if (c.getDesglosePagos() != null && !c.getDesglosePagos().isBlank()) {
            document.add(new Paragraph("Desglose de pagos: " + c.getDesglosePagos(), normal));
        }
        document.add(new Paragraph("Estado: " + texto(c.getEstado() == null ? null : c.getEstado().name()), normal));
        document.add(new Paragraph(" "));

        document.add(crearQr(c));
        if (esSimulado(c)) {
            Paragraph pie = new Paragraph("Emitido con proveedor SIMULADO. Sin validez fiscal.",
                    new Font(Font.FontFamily.HELVETICA, 8, Font.ITALIC, ROJO));
            document.add(pie);
        }

        document.close();
        return out.toByteArray();
    }

    private static byte[] generarTicket(ComprobanteElectronico c, List<ComprobanteDetalle> detalles)
            throws DocumentException {
        Rectangle tamanio = new Rectangle(226, 900);
        Document document = new Document(tamanio, 10, 10, 10, 10);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfWriter.getInstance(document, out);
        document.open();

        Font pequena = new Font(Font.FontFamily.HELVETICA, 7);
        Font negrita = new Font(Font.FontFamily.HELVETICA, 7, Font.BOLD);
        Font titulo = new Font(Font.FontFamily.HELVETICA, 9, Font.BOLD);

        if (esSimulado(c)) {
            Paragraph banner = new Paragraph("*** DOCUMENTO DE PRUEBA - SIN VALIDEZ FISCAL ***",
                    new Font(Font.FontFamily.HELVETICA, 7, Font.BOLD, ROJO));
            banner.setAlignment(Element.ALIGN_CENTER);
            document.add(banner);
        }

        Paragraph encabezado = new Paragraph(c.getTipo().getDescripcion().toUpperCase(), titulo);
        encabezado.setAlignment(Element.ALIGN_CENTER);
        document.add(encabezado);
        Paragraph ruc = new Paragraph("RUC: " + texto(c.getEmisorRuc()), pequena);
        ruc.setAlignment(Element.ALIGN_CENTER);
        document.add(ruc);
        Paragraph razon = new Paragraph(texto(c.getEmisorRazonSocial()), pequena);
        razon.setAlignment(Element.ALIGN_CENTER);
        document.add(razon);
        Paragraph direccion = new Paragraph(texto(c.getEmisorDireccion()), pequena);
        direccion.setAlignment(Element.ALIGN_CENTER);
        document.add(direccion);
        document.add(new Paragraph("--------------------------------------------------",
                new Font(Font.FontFamily.HELVETICA, 7)));

        document.add(new Paragraph("Nro: " + texto(c.getNumeroCompleto()), negrita));
        document.add(new Paragraph("Fecha: "
                + (c.getFechaEmision() == null ? "" : c.getFechaEmision().format(FECHA_HORA)), pequena));
        document.add(new Paragraph("Cliente: " + texto(c.getClienteNombre()), pequena));
        document.add(new Paragraph("Doc: " + texto(c.getClienteTipoDocumento()) + " "
                + texto(c.getClienteNumeroDocumento()), pequena));
        if (esNotaCredito(c)) {
            ComprobanteElectronico ref = c.getComprobanteReferencia();
            document.add(new Paragraph("Ref: " + texto(ref == null ? null : ref.getNumeroCompleto()), pequena));
            if (c.getMotivoNota() != null && !c.getMotivoNota().isBlank()) {
                document.add(new Paragraph("Motivo: " + c.getMotivoNota(), pequena));
            }
        }
        document.add(new Paragraph("--------------------------------------------------",
                new Font(Font.FontFamily.HELVETICA, 7)));

        PdfPTable tabla = new PdfPTable(new float[]{2.6f, 1.0f, 1.4f});
        tabla.setWidthPercentage(100);
        for (ComprobanteDetalle linea : detalles) {
            tabla.addCell(celda(texto(linea.getDescripcion()), pequena, Element.ALIGN_LEFT));
            tabla.addCell(celda(cantidad(linea.getCantidad()), pequena, Element.ALIGN_RIGHT));
            tabla.addCell(celda(soles(linea.getTotalLinea()), pequena, Element.ALIGN_RIGHT));
        }
        document.add(tabla);

        document.add(new Paragraph("--------------------------------------------------",
                new Font(Font.FontFamily.HELVETICA, 7)));
        Paragraph total = new Paragraph("TOTAL: " + soles(c.getTotal()), negrita);
        total.setAlignment(Element.ALIGN_RIGHT);
        document.add(total);
        if (c.getVuelto() != null && c.getVuelto().compareTo(BigDecimal.ZERO) > 0) {
            Paragraph vuelto = new Paragraph("Vuelto: " + soles(c.getVuelto()), pequena);
            vuelto.setAlignment(Element.ALIGN_RIGHT);
            document.add(vuelto);
        }
        document.add(new Paragraph("IGV: " + soles(c.getIgv()), pequena));
        document.add(new Paragraph("Pago: " + texto(c.getFormaPago()), pequena));
        document.add(new Paragraph("Son: " + NumeroALetras.convertir(c.getTotal()), pequena));
        document.add(new Paragraph(" "));

        Image qr = crearQr(c);
        qr.setAlignment(Element.ALIGN_CENTER);
        document.add(qr);

        if (esSimulado(c)) {
            Paragraph pie = new Paragraph("Proveedor SIMULADO. Sin validez fiscal.",
                    new Font(Font.FontFamily.HELVETICA, 7, Font.ITALIC, ROJO));
            pie.setAlignment(Element.ALIGN_CENTER);
            document.add(pie);
        }

        document.close();
        return out.toByteArray();
    }

    private static Image crearQr(ComprobanteElectronico c) throws DocumentException {
        String contenido = texto(c.getEmisorRuc()) + "|" + texto(c.getTipo().getCodigoSunat()) + "|"
                + texto(c.getSerie()) + "|" + texto(String.valueOf(c.getCorrelativo())) + "|"
                + soles(c.getIgv()) + "|" + soles(c.getTotal()) + "|"
                + (c.getFechaEmision() == null ? "" : c.getFechaEmision().format(FECHA_HORA))
                + "|" + texto(c.getClienteTipoDocumento()) + "|"
                + texto(c.getClienteNumeroDocumento()) + "|" + texto(c.getHashXml());
        try {
            BarcodeQRCode qr = new BarcodeQRCode(contenido, 120, 120, null);
            Image imagen = Image.getInstance(qr.getImage());
            imagen.scaleAbsolute(110, 110);
            return imagen;
        } catch (com.itextpdf.text.BadElementException e) {
            throw new DocumentException("No se pudo generar el código QR del comprobante", e);
        }
    }

    private static void agregarTotal(PdfPTable tabla, String etiqueta, BigDecimal valor, Font fuente) {
        tabla.addCell(celda(etiqueta, fuente, Element.ALIGN_RIGHT));
        tabla.addCell(celda(soles(valor), fuente, Element.ALIGN_RIGHT));
    }

    private static PdfPCell celda(String texto, Font fuente, int alineacion) {
        PdfPCell celda = new PdfPCell(new Phrase(texto, fuente));
        celda.setHorizontalAlignment(alineacion);
        celda.setBorderWidth(0.5f);
        return celda;
    }

    private static void agregarReferenciaNota(Document document, ComprobanteElectronico c,
                                              Font normal, Font negrita) throws DocumentException {
        if (!esNotaCredito(c)) {
            return;
        }
        ComprobanteElectronico referencia = c.getComprobanteReferencia();
        document.add(new Paragraph("Comprobante que modifica: "
                + texto(referencia == null ? null : referencia.getNumeroCompleto()), negrita));
        if (c.getMotivoNota() != null && !c.getMotivoNota().isBlank()) {
            document.add(new Paragraph("Motivo: " + c.getMotivoNota(), normal));
        }
    }

    private static boolean esNotaCredito(ComprobanteElectronico c) {
        return ComprobanteElectronico.TipoComprobante.NOTA_CREDITO.equals(c.getTipo());
    }

    private static boolean esSimulado(ComprobanteElectronico c) {
        return c.getProveedor() == null || "SIMULADO".equalsIgnoreCase(c.getProveedor());
    }

    private static String cantidad(BigDecimal valor) {
        if (valor == null) {
            return "0";
        }
        return valor.stripTrailingZeros().toPlainString();
    }

    private static String soles(BigDecimal valor) {
        BigDecimal monto = valor == null ? BigDecimal.ZERO : valor;
        return "S/ " + monto.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor;
    }
}
