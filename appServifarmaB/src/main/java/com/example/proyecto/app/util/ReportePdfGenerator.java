package com.example.proyecto.app.util;

import com.example.proyecto.app.dto.response.AnalisisEstadisticasResponse;
import com.example.proyecto.app.dto.response.EstadisticasVentasResponse;
import com.example.proyecto.app.dto.response.IndicadoresGerencialesResponse;
import com.example.proyecto.app.dto.response.ReporteDigemitResponse;
import com.example.proyecto.app.dto.response.ReporteRentabilidadResponse;
import com.example.proyecto.app.dto.response.ReporteRotacionPermanenciaResponse;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;


/**
 * Generador de reportes en PDF con diseño profesional e institucional.
 * Utiliza iText (com.lowagie.text) para crear documentos con estilo corporativo.
 */
public final class ReportePdfGenerator {

    // ============================================================
    // CONSTANTES DE DISEÑO
    // ============================================================

    private static final Color COLOR_PRIMARIO = new Color(13, 148, 136);
    private static final Color COLOR_SECUNDARIO = new Color(59, 130, 246);
    private static final Color COLOR_ALTERNO = new Color(248, 250, 252);
    private static final Color COLOR_TEXTO = new Color(30, 41, 59);
    private static final Color COLOR_TEXTO_CLARO = new Color(100, 116, 139);
    private static final Color COLOR_BORDE = new Color(203, 213, 225);
    private static final Color COLOR_POSITIVO = new Color(34, 197, 94);
    private static final Color COLOR_ADVERTENCIA = new Color(245, 158, 11);
    private static final Color COLOR_NEGATIVO = new Color(220, 38, 38);
    private static final Color COLOR_BARRA_VACIA = new Color(226, 232, 240);
    private static final Color COLOR_ALTA_FONDO = new Color(220, 252, 231);
    private static final Color COLOR_MEDIA_FONDO = new Color(254, 243, 199);
    private static final Color COLOR_BAJA_FONDO = new Color(254, 226, 226);

    private static final Font FUENTE_TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, COLOR_PRIMARIO);
    private static final Font FUENTE_SUBTITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, COLOR_SECUNDARIO);
    private static final Font FUENTE_TITULO_SECCION = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, COLOR_PRIMARIO);
    private static final Font FUENTE_BOTICA = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, COLOR_TEXTO);
    private static final Font FUENTE_ENCABEZADO_TABLA = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
    private static final Font FUENTE_NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 9, COLOR_TEXTO);
    private static final Font FUENTE_NORMAL_NEGRITA = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, COLOR_TEXTO);
    private static final Font FUENTE_METADATO = FontFactory.getFont(FontFactory.HELVETICA, 8, COLOR_TEXTO_CLARO);
    private static final Font FUENTE_PEQUENA = FontFactory.getFont(FontFactory.HELVETICA, 7, COLOR_TEXTO_CLARO);
    private static final Font FUENTE_KPI_VALOR = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, COLOR_PRIMARIO);

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private ReportePdfGenerator() {}

    private record MetadataPdf(String razonSocial, String usuario, LocalDateTime fechaGeneracion) {}

    // ============================================================
    // MÉTODO AUXILIAR: LOGO (si existe)
    // ============================================================

    private static void agregarLogo(Document document) {
        try {
            java.io.InputStream is = ReportePdfGenerator.class.getResourceAsStream("/logo.png");
            if (is != null) {
                Image logo = Image.getInstance(is.readAllBytes());
                logo.scaleToFit(100, 60);
                logo.setAlignment(Element.ALIGN_LEFT);
                document.add(logo);
            }
        } catch (Exception e) {
        }
    }

    // ============================================================
    // MÉTODO AUXILIAR: PIE DE PÁGINA
    // ============================================================

    private static void agregarPiePagina(PdfWriter writer, String tituloReporte) {
        PdfPageEventHelper event = new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter writer, Document document) {
                PdfContentByte cb = writer.getDirectContent();
                Phrase footer = new Phrase(
                    tituloReporte + " | Generado: " + LocalDateTime.now().format(DATETIME_FORMATTER) +
                    " | Página " + writer.getPageNumber(),
                    FUENTE_PEQUENA
                );
                ColumnText.showTextAligned(cb, Element.ALIGN_CENTER, footer,
                    document.getPageSize().getWidth() / 2,
                    document.bottom() - 20, 0);
            }
        };
        writer.setPageEvent(event);
    }

    private static void agregarPiePagina(PdfWriter writer, String tituloReporte, MetadataPdf metadata) {
        PdfPageEventHelper event = new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter writer, Document document) {
                PdfContentByte cb = writer.getDirectContent();
                String fecha = metadata.fechaGeneracion().format(DATETIME_FORMATTER);
                Phrase principal = new Phrase(
                    tituloReporte + " | Responsable: " + metadata.usuario() +
                    " | Emitido: " + fecha + " | Página " + writer.getPageNumber(),
                    FUENTE_PEQUENA
                );
                Phrase leyenda = new Phrase("Documento generado por ServiFarma", FUENTE_PEQUENA);
                float x = document.getPageSize().getWidth() / 2;
                ColumnText.showTextAligned(cb, Element.ALIGN_CENTER, principal, x, document.bottom() - 14, 0);
                ColumnText.showTextAligned(cb, Element.ALIGN_CENTER, leyenda, x, document.bottom() - 26, 0);
            }
        };
        writer.setPageEvent(event);
    }

    private static MetadataPdf metadata(String razonSocial, String usuario) {
        return new MetadataPdf(texto(razonSocial, "ServiFarma"), texto(usuario, "Sistema"), LocalDateTime.now());
    }

    private static String texto(String valor, String porDefecto) {
        return valor == null || valor.isBlank() ? porDefecto : valor;
    }

    private static BigDecimal nz(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private static String numero(BigDecimal valor) {
        return nz(valor).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String dinero(BigDecimal valor) {
        return "S/ " + numero(valor);
    }

    private static String fecha(LocalDate valor) {
        return valor == null ? "—" : valor.format(DATE_FORMATTER);
    }

    private static String fechaHora(LocalDateTime valor) {
        return valor == null ? "—" : valor.format(DATETIME_FORMATTER);
    }

    private static BigDecimal porcentaje(BigDecimal valor, BigDecimal total) {
        BigDecimal divisor = nz(total);
        if (divisor.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return nz(valor).multiply(BigDecimal.valueOf(100)).divide(divisor, 2, RoundingMode.HALF_UP);
    }

    private static String porcentajeTexto(BigDecimal valor, BigDecimal total) {
        return porcentaje(valor, total).setScale(1, RoundingMode.HALF_UP).toPlainString() + "%";
    }

    private static String porcentajeDirectoTexto(BigDecimal valor) {
        return nz(valor).setScale(1, RoundingMode.HALF_UP).toPlainString() + "%";
    }

    private static String variacionTexto(BigDecimal valor) {
        if (valor == null) {
            return "sin base comparable";
        }
        BigDecimal value = valor.setScale(1, RoundingMode.HALF_UP);
        return (value.signum() >= 0 ? "+" : "") + value.toPlainString() + "%";
    }

    private static BigDecimal maximoValor(List<BigDecimal> valores) {
        BigDecimal maximo = BigDecimal.ZERO;
        for (BigDecimal valor : valores) {
            BigDecimal value = nz(valor);
            if (value.compareTo(maximo) > 0) {
                maximo = value;
            }
        }
        return maximo.compareTo(BigDecimal.ZERO) > 0 ? maximo : BigDecimal.ONE;
    }

    private static Color colorValor(BigDecimal valor) {
        return nz(valor).compareTo(BigDecimal.ZERO) < 0 ? COLOR_NEGATIVO : COLOR_POSITIVO;
    }

    private static Color colorRotacion(String rotacion) {
        if ("Alta".equals(rotacion)) {
            return COLOR_ALTA_FONDO;
        }
        if ("Media".equals(rotacion)) {
            return COLOR_MEDIA_FONDO;
        }
        return COLOR_BAJA_FONDO;
    }

    private static void agregarEncabezado(Document document, String titulo, String periodo, MetadataPdf metadata)
            throws DocumentException {
        PdfPTable cabecera = new PdfPTable(2);
        cabecera.setWidthPercentage(100);
        cabecera.setWidths(new float[]{3f, 2f});

        PdfPCell izquierda = new PdfPCell();
        izquierda.setBorderWidth(0);
        izquierda.setPadding(0);
        izquierda.setPaddingBottom(4);
        izquierda.addElement(new Paragraph(metadata.razonSocial(), FUENTE_BOTICA));
        izquierda.addElement(new Paragraph("Informes gerenciales", FUENTE_METADATO));

        PdfPCell derecha = new PdfPCell();
        derecha.setBorderWidth(0);
        derecha.setHorizontalAlignment(Element.ALIGN_RIGHT);
        derecha.setPadding(0);
        derecha.setPaddingBottom(4);
        derecha.addElement(new Paragraph("Emitido: " + metadata.fechaGeneracion().format(DATETIME_FORMATTER), FUENTE_METADATO));
        derecha.addElement(new Paragraph("Responsable: " + metadata.usuario(), FUENTE_METADATO));

        cabecera.addCell(izquierda);
        cabecera.addCell(derecha);
        document.add(cabecera);
        agregarLinea(document);

        Paragraph tituloParagraph = new Paragraph(titulo, FUENTE_TITULO);
        tituloParagraph.setAlignment(Element.ALIGN_CENTER);
        tituloParagraph.setSpacingBefore(8);
        document.add(tituloParagraph);

        Paragraph periodoParagraph = new Paragraph(periodo, FUENTE_SUBTITULO);
        periodoParagraph.setAlignment(Element.ALIGN_CENTER);
        periodoParagraph.setSpacingAfter(8);
        document.add(periodoParagraph);
    }

    private static void agregarLinea(Document document) throws DocumentException {
        PdfPTable linea = new PdfPTable(1);
        linea.setWidthPercentage(100);
        PdfPCell celda = new PdfPCell();
        celda.setFixedHeight(2.5f);
        celda.setBackgroundColor(COLOR_PRIMARIO);
        celda.setBorderWidth(0);
        linea.addCell(celda);
        document.add(linea);
    }

    private static void agregarTituloSeccion(Document document, String titulo) throws DocumentException {
        Paragraph paragraph = new Paragraph(titulo, FUENTE_TITULO_SECCION);
        paragraph.setSpacingBefore(10);
        paragraph.setSpacingAfter(4);
        document.add(paragraph);
    }

    private static void agregarResumenEjecutivo(Document document, List<String> conclusiones) throws DocumentException {
        agregarTituloSeccion(document, "RESUMEN EJECUTIVO");
        PdfPTable tabla = new PdfPTable(1);
        tabla.setWidthPercentage(100);
        for (int i = 0; i < conclusiones.size(); i++) {
            PdfPCell celda = new PdfPCell(new Phrase("- " + conclusiones.get(i), FUENTE_NORMAL));
            celda.setBackgroundColor(i % 2 == 0 ? COLOR_ALTERNO : Color.WHITE);
            celda.setBorderColor(COLOR_BORDE);
            celda.setBorderWidth(0.5f);
            celda.setPadding(6);
            tabla.addCell(celda);
        }
        document.add(tabla);
    }

    private static void agregarTarjetas(Document document, String[][] metricas) throws DocumentException {
        PdfPTable tabla = new PdfPTable(metricas.length);
        tabla.setWidthPercentage(100);
        float[] anchos = new float[metricas.length];
        for (int i = 0; i < anchos.length; i++) {
            anchos[i] = 1f;
        }
        tabla.setWidths(anchos);
        tabla.setSpacingAfter(8);
        for (String[] metrica : metricas) {
            PdfPCell celda = new PdfPCell();
            celda.setBackgroundColor(COLOR_ALTERNO);
            celda.setBorderColor(COLOR_BORDE);
            celda.setBorderWidth(0.5f);
            celda.setPadding(7);
            celda.addElement(new Paragraph(metrica[0], FUENTE_METADATO));
            celda.addElement(new Paragraph(metrica[1], FUENTE_KPI_VALOR));
            tabla.addCell(celda);
        }
        document.add(tabla);
    }

    private static PdfPTable crearTabla(String[] headers, float[] widths, Color color) throws DocumentException {
        PdfPTable tabla = new PdfPTable(headers.length);
        tabla.setWidthPercentage(100);
        tabla.setWidths(widths);
        tabla.setHeaderRows(1);
        tabla.setSpacingBefore(4);
        tabla.setSpacingAfter(8);
        for (String header : headers) {
            PdfPCell celda = new PdfPCell(new Phrase(header, FUENTE_ENCABEZADO_TABLA));
            celda.setBackgroundColor(color);
            celda.setHorizontalAlignment(Element.ALIGN_CENTER);
            celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
            celda.setPadding(5);
            celda.setBorderColor(COLOR_BORDE);
            celda.setBorderWidth(0.5f);
            tabla.addCell(celda);
        }
        return tabla;
    }

    private static PdfPCell crearCelda(String texto, Font fuente, Color fondo, int alineacion) {
        PdfPCell cell = new PdfPCell(new Phrase(texto, fuente));
        if (fondo != null) {
            cell.setBackgroundColor(fondo);
        }
        cell.setHorizontalAlignment(alineacion);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setPadding(6);
        cell.setBorderColor(COLOR_BORDE);
        cell.setBorderWidth(0.5f);
        return cell;
    }

    private static PdfPCell celdaDato(String valor, int fila, int alineacion) {
        Font fuente = alineacion == Element.ALIGN_LEFT ? FUENTE_NORMAL_NEGRITA : FUENTE_NORMAL;
        return crearCelda(valor, fuente, fila % 2 == 0 ? COLOR_ALTERNO : Color.WHITE, alineacion);
    }

    @SuppressWarnings("unused")
    private static void agregarFila(PdfPTable tabla, String[] valores, int fila, int[] alineaciones) {
        for (int i = 0; i < valores.length; i++) {
            tabla.addCell(celdaDato(valores[i], fila, alineaciones[i]));
        }
    }

    private static PdfPTable crearBarra(BigDecimal valor, BigDecimal maximo, Color color) throws DocumentException {
        BigDecimal denominador = maximo == null || maximo.compareTo(BigDecimal.ZERO) <= 0
                ? BigDecimal.ONE : maximo;
        double porcentajeBarra = nz(valor).multiply(BigDecimal.valueOf(100)).doubleValue()
                / denominador.doubleValue();
        porcentajeBarra = Math.max(0, Math.min(100, porcentajeBarra));
        float ancho = (float) Math.max(0.5, porcentajeBarra);
        float resto = (float) Math.max(0.5, 100.0 - porcentajeBarra);

        PdfPTable barra = new PdfPTable(2);
        barra.setWidthPercentage(100);
        barra.setWidths(new float[]{ancho, resto});

        PdfPCell llena = new PdfPCell();
        llena.setFixedHeight(7);
        llena.setBackgroundColor(color);
        llena.setBorderWidth(0);

        PdfPCell vacia = new PdfPCell();
        vacia.setFixedHeight(7);
        vacia.setBackgroundColor(COLOR_BARRA_VACIA);
        vacia.setBorderWidth(0);

        barra.addCell(llena);
        barra.addCell(vacia);
        return barra;
    }

    private static PdfPCell crearCeldaBarra(BigDecimal valor, BigDecimal maximo, Color color) throws DocumentException {
        PdfPCell contenedor = new PdfPCell();
        contenedor.setPadding(4);
        contenedor.setBorderColor(COLOR_BORDE);
        contenedor.setBorderWidth(0.5f);
        contenedor.addElement(crearBarra(valor, maximo, color));
        return contenedor;
    }

    private static PdfPCell crearCeldaBarraPorcentaje(BigDecimal porcentaje, Color color) throws DocumentException {
        return crearCeldaBarra(nz(porcentaje), BigDecimal.valueOf(100), color);
    }

    private static PdfPCell crearCeldaActividad(BigDecimal valor, BigDecimal maximo, int fila) throws DocumentException {
        PdfPCell contenedor = new PdfPCell();
        contenedor.setPadding(4);
        contenedor.setBackgroundColor(fila % 2 == 0 ? COLOR_ALTERNO : Color.WHITE);
        contenedor.setBorderColor(COLOR_BORDE);
        contenedor.setBorderWidth(0.5f);
        contenedor.addElement(new Paragraph(numero(valor), FUENTE_NORMAL));
        contenedor.addElement(crearBarra(valor, maximo, COLOR_PRIMARIO));
        return contenedor;
    }

    private static PdfPCell crearCeldaRotacion(String rotacion) {
        return crearCelda(texto(rotacion, "—"), FUENTE_NORMAL_NEGRITA, colorRotacion(rotacion), Element.ALIGN_CENTER);
    }

    // ============================================================
    // 1. REPORTE DIGEMIT
    // ============================================================

    public static byte[] generarPdfDigemit(ReporteDigemitResponse reporte) throws DocumentException {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4.rotate());
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            agregarPiePagina(writer, "Reporte DIGEMID - " + reporte.getMes());
            document.open();

            agregarLogo(document);
            Paragraph titulo = new Paragraph("REPORTE DIGEMID", FUENTE_TITULO);
            titulo.setAlignment(Element.ALIGN_CENTER);
            document.add(titulo);

            Paragraph subtitulo = new Paragraph("Mes: " + reporte.getMes(), FUENTE_SUBTITULO);
            subtitulo.setAlignment(Element.ALIGN_CENTER);
            document.add(subtitulo);

            Paragraph fechaGen = new Paragraph("Fecha de generación: " +
                    reporte.getFechaGeneracion().format(DATE_FORMATTER), FUENTE_PEQUENA);
            fechaGen.setAlignment(Element.ALIGN_CENTER);
            document.add(fechaGen);
            document.add(new Paragraph(" "));

            PdfPTable tabla = new PdfPTable(7);
            tabla.setWidthPercentage(100);
            tabla.setSpacingBefore(12);
            tabla.setSpacingAfter(12);
            tabla.setWidths(new float[]{1.2f, 2.2f, 1.8f, 2.0f, 1.2f, 1.5f, 1.0f});

            String[] headers = {"Código", "Producto", "Laboratorio", "Principio Activo", "Lote", "Vencimiento", "Stock"};
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, FUENTE_ENCABEZADO_TABLA));
                cell.setBackgroundColor(COLOR_PRIMARIO);
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                cell.setPadding(5);
                tabla.addCell(cell);
            }

            for (ReporteDigemitResponse.Item item : reporte.getItems()) {
                tabla.addCell(crearCelda(item.getCodigoProducto(), FUENTE_NORMAL, null, Element.ALIGN_CENTER));
                tabla.addCell(crearCelda(item.getNombreProducto(), FUENTE_NORMAL, null, Element.ALIGN_LEFT));
                tabla.addCell(crearCelda(item.getLaboratorio(), FUENTE_NORMAL, null, Element.ALIGN_LEFT));
                tabla.addCell(crearCelda(item.getPrincipioActivo(), FUENTE_NORMAL, null, Element.ALIGN_LEFT));
                tabla.addCell(crearCelda(item.getLote(), FUENTE_NORMAL, null, Element.ALIGN_CENTER));
                tabla.addCell(crearCelda(item.getFechaVencimiento().format(DATE_FORMATTER), FUENTE_NORMAL, null, Element.ALIGN_CENTER));
                tabla.addCell(crearCelda(String.valueOf(item.getCantidad()), FUENTE_NORMAL, null, Element.ALIGN_CENTER));
            }

            document.add(tabla);

            Paragraph nota = new Paragraph(
                "Este reporte ha sido generado automáticamente por el sistema ServiFarma. " +
                "La información contenida es de carácter oficial para fines de control sanitario.",
                FUENTE_PEQUENA
            );
            nota.setAlignment(Element.ALIGN_CENTER);
            document.add(nota);

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            DocumentException de = new DocumentException("Error al generar PDF DIGEMIT: " + e.getMessage());
            de.initCause(e);
            throw de;
        }
    }

    // ============================================================
    // 2. REPORTE DE RENTABILIDAD
    // ============================================================

    public static byte[] generarPdfRentabilidad(ReporteRentabilidadResponse reporte,
                                                String razonSocial,
                                                String usuario) throws DocumentException {
        MetadataPdf metadata = metadata(razonSocial, usuario);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4);
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            agregarPiePagina(writer, "Reporte de Rentabilidad", metadata);
            document.open();

            agregarEncabezado(
                document,
                "REPORTE DE RENTABILIDAD REAL",
                "Período: " + fecha(reporte.getFechaInicio()) + " al " + fecha(reporte.getFechaFin()),
                metadata
            );

            BigDecimal ingresos = nz(reporte.getIngresosTotales());
            BigDecimal costos = nz(reporte.getCostoVentas());
            BigDecimal mermas = nz(reporte.getMermas());
            BigDecimal margenBruto = nz(reporte.getMargenBruto());
            BigDecimal margenNeto = nz(reporte.getMargenNeto());

            ReporteRentabilidadResponse.RentabilidadCategoria categoriaTop = null;
            if (reporte.getCategorias() != null) {
                for (ReporteRentabilidadResponse.RentabilidadCategoria categoria : reporte.getCategorias()) {
                    if (categoriaTop == null || nz(categoria.getMargen()).compareTo(nz(categoriaTop.getMargen())) > 0) {
                        categoriaTop = categoria;
                    }
                }
            }

            ReporteRentabilidadResponse.ProductoMargen productoTop = null;
            if (reporte.getProductosMayorMargen() != null) {
                for (ReporteRentabilidadResponse.ProductoMargen producto : reporte.getProductosMayorMargen()) {
                    if (productoTop == null || nz(producto.getMargen()).compareTo(nz(productoTop.getMargen())) > 0) {
                        productoTop = producto;
                    }
                }
            }

            List<String> conclusiones = new ArrayList<>();
            if (ingresos.compareTo(BigDecimal.ZERO) > 0) {
                conclusiones.add("El margen neto del período alcanzó " + dinero(margenNeto) +
                    ", equivalente al " + porcentajeTexto(margenNeto, ingresos) + " de los ingresos totales.");
            } else {
                conclusiones.add("No se registraron ingresos en el período analizado, por lo que el margen neto es cero.");
            }
            BigDecimal variacion = reporte.getVariacionMargenNeto() != null
                    ? reporte.getVariacionMargenNeto() : reporte.getVariacionIngresos();
            if (variacion != null) {
                conclusiones.add("La evolución frente al período anterior fue " + variacionTexto(variacion) +
                    " en " + (reporte.getVariacionMargenNeto() != null ? "el margen neto" : "los ingresos") + ".");
            } else {
                conclusiones.add("No existe un período anterior comparable con el mismo rango de fechas.");
            }
            if (categoriaTop != null) {
                conclusiones.add("La categoría " + texto(categoriaTop.getCategoriaNombre(), "N/A") +
                    " concentró el mayor margen, con " + dinero(categoriaTop.getMargen()) + ".");
            }
            if (mermas.compareTo(BigDecimal.ZERO) > 0) {
                conclusiones.add("Las mermas representan el " + porcentajeTexto(mermas, ingresos) +
                    " de los ingresos y requieren seguimiento.");
            } else if (productoTop != null) {
                conclusiones.add("El producto con mayor margen fue " + texto(productoTop.getProductoNombre(), "N/A") +
                    " (" + dinero(productoTop.getMargen()) + ").");
            } else {
                conclusiones.add("No se registraron mermas en el período analizado.");
            }
            agregarResumenEjecutivo(document, conclusiones);

            agregarTarjetas(document, new String[][]{
                {"Ingresos totales", dinero(ingresos)},
                {"Costo de ventas", dinero(costos)},
                {"Mermas", dinero(mermas)},
                {"Margen bruto", dinero(margenBruto)},
                {"Margen neto", dinero(margenNeto)},
                {"Margen sobre ingresos", porcentajeTexto(margenNeto, ingresos)}
            });

            if (reporte.getSerieTemporal() != null && !reporte.getSerieTemporal().isEmpty()) {
                agregarTituloSeccion(document, "EVOLUCIÓN " + texto(reporte.getGranularidadSerie(), "DEL PERÍODO").toUpperCase());
                PdfPTable tabla = crearTabla(
                    new String[]{"Período", "Ingresos", "Costos", "Margen", "Tendencia"},
                    new float[]{2.0f, 1.6f, 1.6f, 1.6f, 2.2f},
                    COLOR_SECUNDARIO
                );
                List<BigDecimal> margenes = new ArrayList<>();
                for (ReporteRentabilidadResponse.SerieTemporal punto : reporte.getSerieTemporal()) {
                    margenes.add(nz(punto.getIngresos()).subtract(nz(punto.getCostos())));
                }
                BigDecimal maximo = maximoValor(margenes);
                int fila = 0;
                for (ReporteRentabilidadResponse.SerieTemporal punto : reporte.getSerieTemporal()) {
                    BigDecimal ingreso = nz(punto.getIngresos());
                    BigDecimal costo = nz(punto.getCostos());
                    BigDecimal margen = ingreso.subtract(costo);
                    tabla.addCell(celdaDato(texto(punto.getPeriodo(), "—"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(dinero(ingreso), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(dinero(costo), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(dinero(margen), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(crearCeldaBarra(margen, maximo, colorValor(margen)));
                    fila++;
                }
                document.add(tabla);
            }

            if (reporte.getCategorias() != null && !reporte.getCategorias().isEmpty()) {
                agregarTituloSeccion(document, "RENTABILIDAD POR CATEGORÍA");
                PdfPTable tabla = crearTabla(
                    new String[]{"Categoría", "Ingresos", "Costos", "Margen", "Participación"},
                    new float[]{2.0f, 1.5f, 1.5f, 1.5f, 2.0f},
                    COLOR_PRIMARIO
                );
                List<BigDecimal> margenes = new ArrayList<>();
                for (ReporteRentabilidadResponse.RentabilidadCategoria categoria : reporte.getCategorias()) {
                    margenes.add(nz(categoria.getMargen()));
                }
                BigDecimal maximo = maximoValor(margenes);
                int fila = 0;
                for (ReporteRentabilidadResponse.RentabilidadCategoria categoria : reporte.getCategorias()) {
                    BigDecimal margen = nz(categoria.getMargen());
                    tabla.addCell(celdaDato(texto(categoria.getCategoriaNombre(), "N/A"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(dinero(categoria.getIngresos()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(dinero(categoria.getCostos()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(dinero(margen), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(crearCeldaBarra(margen, maximo, colorValor(margen)));
                    fila++;
                }
                document.add(tabla);
            }

            if (reporte.getProductosMayorMargen() != null && !reporte.getProductosMayorMargen().isEmpty()) {
                agregarTituloSeccion(document, "PRODUCTOS CON MAYOR MARGEN");
                PdfPTable tabla = crearTabla(
                    new String[]{"Producto", "Categoría", "Unidades", "Ingresos", "Margen", "Tendencia"},
                    new float[]{2.4f, 1.4f, 1.0f, 1.4f, 1.4f, 1.8f},
                    COLOR_PRIMARIO
                );
                List<BigDecimal> margenes = new ArrayList<>();
                for (ReporteRentabilidadResponse.ProductoMargen producto : reporte.getProductosMayorMargen()) {
                    margenes.add(nz(producto.getMargen()));
                }
                BigDecimal maximo = maximoValor(margenes);
                int fila = 0;
                for (ReporteRentabilidadResponse.ProductoMargen producto : reporte.getProductosMayorMargen()) {
                    if (fila >= 5) {
                        break;
                    }
                    BigDecimal margen = nz(producto.getMargen());
                    tabla.addCell(celdaDato(texto(producto.getProductoNombre(), "N/A"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(texto(producto.getCategoriaNombre(), "N/A"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(String.valueOf(producto.getUnidadesVendidas()), fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(dinero(producto.getIngresos()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(dinero(margen), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(crearCeldaBarra(margen, maximo, colorValor(margen)));
                    fila++;
                }
                document.add(tabla);
            }

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            DocumentException de = new DocumentException("Error al generar PDF de rentabilidad: " + e.getMessage());
            de.initCause(e);
            throw de;
        }
    }

    // ============================================================
    // 3. ESTADÍSTICAS DE VENTAS
    // ============================================================

    public static byte[] generarPdfEstadisticas(EstadisticasVentasResponse estadisticas,
                                                String razonSocial,
                                                String usuario) throws DocumentException {
        MetadataPdf metadata = metadata(razonSocial, usuario);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4);
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            agregarPiePagina(writer, "Estadísticas de Ventas", metadata);
            document.open();

            agregarEncabezado(
                document,
                "ESTADÍSTICAS DE VENTAS",
                "Período: " + fechaHora(estadisticas.getFechaInicio()) + " al " + fechaHora(estadisticas.getFechaFin()),
                metadata
            );

            BigDecimal total = nz(estadisticas.getTotalVentas());
            long transacciones = estadisticas.getTotalTransacciones() == null ? 0 : estadisticas.getTotalTransacciones();
            List<String> conclusiones = new ArrayList<>();
            conclusiones.add("Se registraron " + transacciones + " transacciones por " + dinero(total) +
                ", con un ticket promedio de " + dinero(estadisticas.getTicketPromedio()) + ".");
            conclusiones.add(estadisticas.getVariacionPorcentual() == null
                    ? "No existe un período anterior comparable con el mismo rango de fechas."
                    : "La facturación varió " + variacionTexto(estadisticas.getVariacionPorcentual()) +
                      " frente al período anterior.");

            EstadisticasVentasResponse.DistribucionPago medioTop = null;
            if (estadisticas.getDistribucionMediosPago() != null) {
                for (EstadisticasVentasResponse.DistribucionPago medio : estadisticas.getDistribucionMediosPago()) {
                    if (medioTop == null || nz(medio.getTotal()).compareTo(nz(medioTop.getTotal())) > 0) {
                        medioTop = medio;
                    }
                }
            }
            if (medioTop != null) {
                conclusiones.add("El medio de pago principal fue " + texto(String.valueOf(medioTop.getMedioPago()), "N/A") +
                    ", con " + dinero(medioTop.getTotal()) + " (" + porcentajeTexto(medioTop.getTotal(), total) + ").");
            }

            EstadisticasVentasResponse.ProductoTop productoTop = null;
            if (estadisticas.getProductosMasVendidos() != null) {
                for (EstadisticasVentasResponse.ProductoTop producto : estadisticas.getProductosMasVendidos()) {
                    if (productoTop == null || nz(producto.getTotalFacturado()).compareTo(nz(productoTop.getTotalFacturado())) > 0) {
                        productoTop = producto;
                    }
                }
            }
            if (productoTop != null) {
                conclusiones.add("El producto de mayor facturación fue " + texto(productoTop.getProductoNombre(), "N/A") +
                    ", con " + productoTop.getCantidadVendida() + " unidades vendidas.");
            }
            agregarResumenEjecutivo(document, conclusiones);

            agregarTarjetas(document, new String[][]{
                {"Total ventas", dinero(total)},
                {"Transacciones", String.valueOf(transacciones)},
                {"Ticket promedio", dinero(estadisticas.getTicketPromedio())},
                {"Variación", variacionTexto(estadisticas.getVariacionPorcentual())}
            });

            if (estadisticas.getDistribucionMediosPago() != null && !estadisticas.getDistribucionMediosPago().isEmpty()) {
                agregarTituloSeccion(document, "DISTRIBUCIÓN POR MEDIO DE PAGO");
                PdfPTable tabla = crearTabla(
                    new String[]{"Medio de pago", "Monto", "Transacciones", "Participación", "Distribución"},
                    new float[]{1.8f, 1.5f, 1.2f, 1.2f, 2.0f},
                    COLOR_SECUNDARIO
                );
                List<BigDecimal> montos = new ArrayList<>();
                for (EstadisticasVentasResponse.DistribucionPago medio : estadisticas.getDistribucionMediosPago()) {
                    montos.add(nz(medio.getTotal()));
                }
                BigDecimal maximo = maximoValor(montos);
                int fila = 0;
                for (EstadisticasVentasResponse.DistribucionPago medio : estadisticas.getDistribucionMediosPago()) {
                    BigDecimal monto = nz(medio.getTotal());
                    tabla.addCell(celdaDato(texto(String.valueOf(medio.getMedioPago()), "N/A"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(dinero(monto), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(String.valueOf(medio.getCantidadTransacciones()), fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(porcentajeTexto(monto, total), fila, Element.ALIGN_CENTER));
                    tabla.addCell(crearCeldaBarra(monto, maximo, COLOR_PRIMARIO));
                    fila++;
                }
                document.add(tabla);
            }

            if (estadisticas.getProductosMasVendidos() != null && !estadisticas.getProductosMasVendidos().isEmpty()) {
                agregarTituloSeccion(document, "PRODUCTOS MÁS VENDIDOS");
                PdfPTable tabla = crearTabla(
                    new String[]{"Producto", "Unidades", "Facturación", "Participación", "Distribución"},
                    new float[]{2.6f, 1.0f, 1.5f, 1.2f, 2.0f},
                    COLOR_PRIMARIO
                );
                List<BigDecimal> facturaciones = new ArrayList<>();
                for (EstadisticasVentasResponse.ProductoTop producto : estadisticas.getProductosMasVendidos()) {
                    facturaciones.add(nz(producto.getTotalFacturado()));
                }
                BigDecimal maximo = maximoValor(facturaciones);
                int fila = 0;
                for (EstadisticasVentasResponse.ProductoTop producto : estadisticas.getProductosMasVendidos()) {
                    if (fila >= 10) {
                        break;
                    }
                    BigDecimal facturado = nz(producto.getTotalFacturado());
                    tabla.addCell(celdaDato(texto(producto.getProductoNombre(), "N/A"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(String.valueOf(producto.getCantidadVendida()), fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(dinero(facturado), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(porcentajeTexto(facturado, total), fila, Element.ALIGN_CENTER));
                    tabla.addCell(crearCeldaBarra(facturado, maximo, COLOR_SECUNDARIO));
                    fila++;
                }
                document.add(tabla);
            }

            if (estadisticas.getTendenciaDiaria() != null && !estadisticas.getTendenciaDiaria().isEmpty()) {
                agregarTituloSeccion(document, "TENDENCIA DIARIA");
                PdfPTable tabla = crearTabla(
                    new String[]{"Fecha", "Total", "Distribución"},
                    new float[]{1.5f, 1.5f, 4.0f},
                    COLOR_SECUNDARIO
                );
                List<BigDecimal> totales = new ArrayList<>();
                for (EstadisticasVentasResponse.TendenciaDiaria dia : estadisticas.getTendenciaDiaria()) {
                    totales.add(nz(dia.getTotal()));
                }
                BigDecimal maximo = maximoValor(totales);
                int fila = 0;
                for (EstadisticasVentasResponse.TendenciaDiaria dia : estadisticas.getTendenciaDiaria()) {
                    if (fila >= 7) {
                        break;
                    }
                    tabla.addCell(celdaDato(fecha(dia.getFecha()), fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(dinero(dia.getTotal()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(crearCeldaBarra(dia.getTotal(), maximo, COLOR_PRIMARIO));
                    fila++;
                }
                document.add(tabla);
            }

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            DocumentException de = new DocumentException("Error al generar PDF de estadísticas: " + e.getMessage());
            de.initCause(e);
            throw de;
        }
    }

    public static byte[] generarPdfAnalisisEstadisticas(AnalisisEstadisticasResponse analisis,
                                                        String razonSocial,
                                                        String usuario) throws DocumentException {
        MetadataPdf metadata = metadata(razonSocial, usuario);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4);
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            agregarPiePagina(writer, "Análisis de Estadísticas", metadata);
            document.open();

            agregarEncabezado(
                document,
                "ANÁLISIS DE ESTADÍSTICAS DE VENTAS",
                "Período: " + texto(analisis.getFechaInicio(), "—") + " al " + texto(analisis.getFechaFin(), "—") +
                    " · " + (analisis.getDiasPeriodo() == null ? 0 : analisis.getDiasPeriodo()) + " días" +
                    " · granularidad: " + texto(analisis.getGranularidad(), "día"),
                metadata
            );

            BigDecimal total = nz(analisis.getTotalVentas());
            long transacciones = analisis.getTotalTransacciones() == null ? 0 : analisis.getTotalTransacciones();
            String granularidad = texto(analisis.getGranularidad(), "período");

            AnalisisEstadisticasResponse.SerieVenta mejorPeriodo = null;
            AnalisisEstadisticasResponse.AgrupacionVenta mejorHora = null;
            AnalisisEstadisticasResponse.AgrupacionVenta mejorDia = null;
            AnalisisEstadisticasResponse.MedioPagoVenta medioPrincipal = null;
            AnalisisEstadisticasResponse.ProductoVenta productoPrincipal = null;
            AnalisisEstadisticasResponse.CategoriaVenta categoriaPrincipal = null;
            AnalisisEstadisticasResponse.AgrupacionVenta vendedorPrincipal = null;
            if (analisis.getSerieVentas() != null) {
                for (AnalisisEstadisticasResponse.SerieVenta punto : analisis.getSerieVentas()) {
                    if (mejorPeriodo == null || nz(punto.getTotal()).compareTo(nz(mejorPeriodo.getTotal())) > 0) {
                        mejorPeriodo = punto;
                    }
                }
            }
            if (analisis.getVentasPorHora() != null) {
                for (AnalisisEstadisticasResponse.AgrupacionVenta hora : analisis.getVentasPorHora()) {
                    if (mejorHora == null || nz(hora.getTotal()).compareTo(nz(mejorHora.getTotal())) > 0) {
                        mejorHora = hora;
                    }
                }
            }
            if (analisis.getVentasPorDiaSemana() != null) {
                for (AnalisisEstadisticasResponse.AgrupacionVenta dia : analisis.getVentasPorDiaSemana()) {
                    if (mejorDia == null || nz(dia.getTotal()).compareTo(nz(mejorDia.getTotal())) > 0) {
                        mejorDia = dia;
                    }
                }
            }
            if (analisis.getDistribucionMediosPago() != null) {
                for (AnalisisEstadisticasResponse.MedioPagoVenta medio : analisis.getDistribucionMediosPago()) {
                    BigDecimal participacion = medio.getPorcentaje() != null
                            ? medio.getPorcentaje() : porcentaje(medio.getTotal(), total);
                    BigDecimal participacionPrincipal = medioPrincipal == null
                            ? BigDecimal.ZERO
                            : (medioPrincipal.getPorcentaje() != null
                                ? medioPrincipal.getPorcentaje() : porcentaje(medioPrincipal.getTotal(), total));
                    if (participacion.compareTo(participacionPrincipal) > 0) {
                        medioPrincipal = medio;
                    }
                }
            }
            if (analisis.getTopProductos() != null && !analisis.getTopProductos().isEmpty()) {
                productoPrincipal = analisis.getTopProductos().get(0);
            }
            if (analisis.getTopCategorias() != null && !analisis.getTopCategorias().isEmpty()) {
                categoriaPrincipal = analisis.getTopCategorias().get(0);
            }
            if (analisis.getVentasPorVendedor() != null && !analisis.getVentasPorVendedor().isEmpty()) {
                vendedorPrincipal = analisis.getVentasPorVendedor().get(0);
            }

            List<String> conclusiones = new ArrayList<>();
            conclusiones.add("Las ventas totales ascendieron a " + dinero(total) + " en " + transacciones +
                " transacciones, con un ticket promedio de " + dinero(analisis.getTicketPromedio()) +
                " (" + variacionTexto(analisis.getVariacionTotalVentas()) + " frente al período anterior).");
            if (mejorPeriodo != null) {
                BigDecimal promedio = analisis.getSerieVentas() == null || analisis.getSerieVentas().isEmpty()
                        ? BigDecimal.ZERO : total.divide(BigDecimal.valueOf(analisis.getSerieVentas().size()), 2, RoundingMode.HALF_UP);
                conclusiones.add("El mejor " + granularidad + " fue " + texto(mejorPeriodo.getPeriodo(), "—") +
                    " con " + dinero(mejorPeriodo.getTotal()) + "; el promedio por " + granularidad +
                    " fue " + dinero(promedio) + ".");
            } else {
                conclusiones.add("No se dispone de una serie temporal suficiente para identificar el mejor " + granularidad + ".");
            }
            if (mejorHora != null || mejorDia != null) {
                conclusiones.add("La hora de mayor facturación fue " +
                    texto(mejorHora == null ? "—" : mejorHora.getEtiqueta(), "—") + " y el día más activo fue " +
                    texto(mejorDia == null ? "—" : mejorDia.getEtiqueta(), "—") + ".");
            }
            if (medioPrincipal != null) {
                BigDecimal participacion = medioPrincipal.getPorcentaje() != null
                        ? medioPrincipal.getPorcentaje() : porcentaje(medioPrincipal.getTotal(), total);
                conclusiones.add("El medio de pago principal fue " + texto(medioPrincipal.getMedioPago(), "N/A") +
                    ", con el " + porcentajeDirectoTexto(participacion) + " del total facturado.");
            }
            if (productoPrincipal != null || categoriaPrincipal != null) {
                conclusiones.add("El producto " + texto(productoPrincipal == null ? "N/A" : productoPrincipal.getNombre(), "N/A") +
                    " lideró las unidades vendidas y la categoría " +
                    texto(categoriaPrincipal == null ? "N/A" : categoriaPrincipal.getNombre(), "N/A") +
                    " concentró la mayor facturación" +
                    (vendedorPrincipal == null ? "." : "; " + texto(vendedorPrincipal.getEtiqueta(), "N/A") +
                     " encabezó la facturación por vendedor."));
            }
            agregarResumenEjecutivo(document, conclusiones);

            agregarTarjetas(document, new String[][]{
                {"Total ventas", dinero(total)},
                {"Transacciones", String.valueOf(transacciones)},
                {"Ticket promedio", dinero(analisis.getTicketPromedio())},
                {"Variación de ventas", variacionTexto(analisis.getVariacionTotalVentas())}
            });

            if (analisis.getSerieVentas() != null && !analisis.getSerieVentas().isEmpty()) {
                agregarTituloSeccion(document, "EVOLUCIÓN POR " + granularidad.toUpperCase());
                PdfPTable tabla = crearTabla(
                    new String[]{"Período", "Ventas", "Transacciones", "Ticket", "Distribución"},
                    new float[]{2.0f, 1.5f, 1.2f, 1.4f, 2.0f},
                    COLOR_PRIMARIO
                );
                List<BigDecimal> totales = new ArrayList<>();
                for (AnalisisEstadisticasResponse.SerieVenta punto : analisis.getSerieVentas()) {
                    totales.add(nz(punto.getTotal()));
                }
                BigDecimal maximo = maximoValor(totales);
                int fila = 0;
                for (AnalisisEstadisticasResponse.SerieVenta punto : analisis.getSerieVentas()) {
                    tabla.addCell(celdaDato(texto(punto.getPeriodo(), "—"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(dinero(punto.getTotal()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(String.valueOf(punto.getTransacciones()), fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(dinero(punto.getTicketPromedio()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(crearCeldaBarra(punto.getTotal(), maximo, COLOR_PRIMARIO));
                    fila++;
                }
                document.add(tabla);
            }

            if (analisis.getDistribucionMediosPago() != null && !analisis.getDistribucionMediosPago().isEmpty()) {
                agregarTituloSeccion(document, "DISTRIBUCIÓN POR MEDIO DE PAGO");
                PdfPTable tabla = crearTabla(
                    new String[]{"Medio de pago", "Monto", "Transacciones", "Participación", "Distribución"},
                    new float[]{1.8f, 1.5f, 1.2f, 1.2f, 2.0f},
                    COLOR_SECUNDARIO
                );
                List<BigDecimal> porcentajes = new ArrayList<>();
                for (AnalisisEstadisticasResponse.MedioPagoVenta medio : analisis.getDistribucionMediosPago()) {
                    porcentajes.add(medio.getPorcentaje() != null
                            ? medio.getPorcentaje() : porcentaje(medio.getTotal(), total));
                }
                BigDecimal maximo = maximoValor(porcentajes);
                int fila = 0;
                for (AnalisisEstadisticasResponse.MedioPagoVenta medio : analisis.getDistribucionMediosPago()) {
                    BigDecimal participacion = medio.getPorcentaje() != null
                            ? medio.getPorcentaje() : porcentaje(medio.getTotal(), total);
                    tabla.addCell(celdaDato(texto(medio.getMedioPago(), "N/A"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(dinero(medio.getTotal()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(String.valueOf(medio.getTransacciones()), fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(porcentajeDirectoTexto(participacion), fila, Element.ALIGN_CENTER));
                    tabla.addCell(crearCeldaBarra(participacion, maximo, COLOR_PRIMARIO));
                    fila++;
                }
                document.add(tabla);
            }

            if (analisis.getTopProductos() != null && !analisis.getTopProductos().isEmpty()) {
                agregarTituloSeccion(document, "PRODUCTOS CON MAYOR DEMANDA");
                PdfPTable tabla = crearTabla(
                    new String[]{"Producto", "Unidades", "Facturación", "Participación", "Distribución"},
                    new float[]{2.6f, 1.0f, 1.5f, 1.2f, 2.0f},
                    COLOR_PRIMARIO
                );
                List<BigDecimal> facturaciones = new ArrayList<>();
                for (AnalisisEstadisticasResponse.ProductoVenta producto : analisis.getTopProductos()) {
                    facturaciones.add(nz(producto.getTotalFacturado()));
                }
                BigDecimal maximo = maximoValor(facturaciones);
                int fila = 0;
                for (AnalisisEstadisticasResponse.ProductoVenta producto : analisis.getTopProductos()) {
                    if (fila >= 10) {
                        break;
                    }
                    tabla.addCell(celdaDato(texto(producto.getNombre(), "N/A"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(String.valueOf(producto.getCantidad()), fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(dinero(producto.getTotalFacturado()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(porcentajeTexto(producto.getTotalFacturado(), total), fila, Element.ALIGN_CENTER));
                    tabla.addCell(crearCeldaBarra(producto.getTotalFacturado(), maximo, COLOR_SECUNDARIO));
                    fila++;
                }
                document.add(tabla);
            }

            if (analisis.getTopCategorias() != null && !analisis.getTopCategorias().isEmpty()) {
                agregarTituloSeccion(document, "CATEGORÍAS CON MAYOR FACTURACIÓN");
                PdfPTable tabla = crearTabla(
                    new String[]{"Categoría", "Unidades", "Facturación", "Participación", "Distribución"},
                    new float[]{2.2f, 1.0f, 1.5f, 1.2f, 2.0f},
                    COLOR_PRIMARIO
                );
                List<BigDecimal> facturaciones = new ArrayList<>();
                for (AnalisisEstadisticasResponse.CategoriaVenta categoria : analisis.getTopCategorias()) {
                    facturaciones.add(nz(categoria.getTotalFacturado()));
                }
                BigDecimal maximo = maximoValor(facturaciones);
                int fila = 0;
                for (AnalisisEstadisticasResponse.CategoriaVenta categoria : analisis.getTopCategorias()) {
                    if (fila >= 8) {
                        break;
                    }
                    tabla.addCell(celdaDato(texto(categoria.getNombre(), "N/A"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(String.valueOf(categoria.getUnidades()), fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(dinero(categoria.getTotalFacturado()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(porcentajeTexto(categoria.getTotalFacturado(), total), fila, Element.ALIGN_CENTER));
                    tabla.addCell(crearCeldaBarra(categoria.getTotalFacturado(), maximo, COLOR_PRIMARIO));
                    fila++;
                }
                document.add(tabla);
            }

            List<String[]> patrones = new ArrayList<>();
            if (analisis.getVentasPorHora() != null) {
                for (AnalisisEstadisticasResponse.AgrupacionVenta hora : analisis.getVentasPorHora()) {
                    patrones.add(new String[]{"Hora", texto(hora.getEtiqueta(), "—"), dinero(hora.getTotal()),
                        String.valueOf(hora.getTransacciones()), numero(hora.getTotal())});
                }
            }
            if (analisis.getVentasPorDiaSemana() != null) {
                for (AnalisisEstadisticasResponse.AgrupacionVenta dia : analisis.getVentasPorDiaSemana()) {
                    patrones.add(new String[]{"Día", texto(dia.getEtiqueta(), "—"), dinero(dia.getTotal()),
                        String.valueOf(dia.getTransacciones()), numero(dia.getTotal())});
                }
            }
            if (analisis.getVentasPorVendedor() != null) {
                for (AnalisisEstadisticasResponse.AgrupacionVenta vendedor : analisis.getVentasPorVendedor()) {
                    patrones.add(new String[]{"Vendedor", texto(vendedor.getEtiqueta(), "—"), dinero(vendedor.getTotal()),
                        String.valueOf(vendedor.getTransacciones()), numero(vendedor.getTotal())});
                }
            }
            if (!patrones.isEmpty()) {
                agregarTituloSeccion(document, "PATRONES OPERATIVOS DE VENTA");
                PdfPTable tabla = crearTabla(
                    new String[]{"Dimensión", "Etiqueta", "Ventas", "Transacciones", "Distribución"},
                    new float[]{1.2f, 1.8f, 1.5f, 1.2f, 2.0f},
                    COLOR_SECUNDARIO
                );
                List<BigDecimal> valoresBarra = new ArrayList<>();
                for (String[] patron : patrones) {
                    valoresBarra.add(nz(new BigDecimal(patron[4])));
                }
                BigDecimal maximo = maximoValor(valoresBarra);
                int fila = 0;
                for (String[] patron : patrones) {
                    if (fila >= 14) {
                        break;
                    }
                    tabla.addCell(celdaDato(patron[0], fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(patron[1], fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(patron[2], fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(patron[3], fila, Element.ALIGN_CENTER));
                    tabla.addCell(crearCeldaBarra(new BigDecimal(patron[4]), maximo, COLOR_PRIMARIO));
                    fila++;
                }
                document.add(tabla);
            }

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            DocumentException de = new DocumentException("Error al generar PDF de análisis de estadísticas: " + e.getMessage());
            de.initCause(e);
            throw de;
        }
    }

    // ============================================================
    // 4. REPORTE DE ROTACIÓN Y PERMANENCIA (RF15)
    // ============================================================

    public static byte[] generarPdfRotacionPermanencia(ReporteRotacionPermanenciaResponse reporte,
                                                       String razonSocial,
                                                       String usuario) throws DocumentException {
        MetadataPdf metadata = metadata(razonSocial, usuario);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4.rotate());
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            agregarPiePagina(writer, "Reporte de Rotación y Permanencia", metadata);
            document.open();

            agregarEncabezado(
                document,
                "REPORTE DE ROTACIÓN Y PERMANENCIA",
                "Período: " + fecha(reporte.getFechaInicio()) + " al " + fecha(reporte.getFechaFin()),
                metadata
            );

            int diasBaja = reporte.getDiasSinVentasBaja() == null ? 0 : reporte.getDiasSinVentasBaja();
            String criterios = "Criterios: baja rotación si supera " + diasBaja + " días sin ventas" +
                    " | alta ≥ " + numero(reporte.getCorteRotacionAltaUnidadesDia()) + " unidades/día" +
                    " | media ≥ " + numero(reporte.getCorteRotacionMediaUnidadesDia()) + " unidades/día";
            Paragraph umbrales = new Paragraph(criterios, FUENTE_METADATO);
            umbrales.setAlignment(Element.ALIGN_CENTER);
            umbrales.setSpacingAfter(8);
            document.add(umbrales);

            ReporteRotacionPermanenciaResponse.ResumenRotacion resumen = reporte.getResumen();
            long totalProductos = resumen == null ? reporte.getTotalProductos() : resumen.getTotalProductos();
            long totalLotes = resumen == null ? reporte.getTotalLotes() : resumen.getTotalLotes();
            long productosAlta = resumen == null ? 0 : resumen.getProductosAlta();
            long productosMedia = resumen == null ? 0 : resumen.getProductosMedia();
            long productosBaja = resumen == null ? 0 : resumen.getProductosBaja();
            long lotesAlta = resumen == null ? 0 : resumen.getLotesAlta();
            long lotesMedia = resumen == null ? 0 : resumen.getLotesMedia();
            long lotesBaja = resumen == null ? 0 : resumen.getLotesBaja();
            long unidadesProductos = resumen == null ? 0 : resumen.getUnidadesVendidasProductos();
            long unidadesLotes = resumen == null ? 0 : resumen.getUnidadesVendidasLotes();

            List<String> conclusiones = new ArrayList<>();
            conclusiones.add("Se evaluaron " + totalProductos + " productos y " + totalLotes +
                " lotes durante el período comprendido entre " + fecha(reporte.getFechaInicio()) +
                " y " + fecha(reporte.getFechaFin()) + ".");
            conclusiones.add("La rotación alta agrupó " + productosAlta + " productos (" +
                porcentajeTexto(BigDecimal.valueOf(productosAlta), BigDecimal.valueOf(totalProductos)) +
                ") y " + lotesAlta + " lotes (" +
                porcentajeTexto(BigDecimal.valueOf(lotesAlta), BigDecimal.valueOf(totalLotes)) + ").");
            conclusiones.add("La rotación baja comprendió " + productosBaja + " productos y " + lotesBaja +
                " lotes, con un criterio de " + diasBaja + " días sin ventas.");
            conclusiones.add("Se registraron " + unidadesProductos + " unidades vendidas por producto y " +
                unidadesLotes + " por lote; se recomienda priorizar la reposición de los artículos de alta rotación.");
            agregarResumenEjecutivo(document, conclusiones);

            agregarTarjetas(document, new String[][]{
                {"Productos evaluados", String.valueOf(totalProductos)},
                {"Lotes evaluados", String.valueOf(totalLotes)},
                {"Productos alta", String.valueOf(productosAlta)},
                {"Productos media", String.valueOf(productosMedia)},
                {"Productos baja", String.valueOf(productosBaja)},
                {"Unidades vendidas", String.valueOf(unidadesProductos + unidadesLotes)}
            });

            agregarTituloSeccion(document, "DISTRIBUCIÓN DE ROTACIÓN");
            PdfPTable distribucion = crearTabla(
                new String[]{"Nivel", "Productos", "% productos", "Lotes", "% lotes", "Distribución"},
                new float[]{1.4f, 1.2f, 1.2f, 1.2f, 1.2f, 2.4f},
                COLOR_PRIMARIO
            );
            long[][] niveles = {
                {productosAlta, lotesAlta},
                {productosMedia, lotesMedia},
                {productosBaja, lotesBaja}
            };
            String[] etiquetas = {"Alta", "Media", "Baja"};
            Color[] colores = {COLOR_POSITIVO, COLOR_ADVERTENCIA, COLOR_NEGATIVO};
            for (int i = 0; i < etiquetas.length; i++) {
                long productos = niveles[i][0];
                long lotes = niveles[i][1];
                BigDecimal pctProductos = porcentaje(BigDecimal.valueOf(productos), BigDecimal.valueOf(totalProductos));
                distribucion.addCell(celdaDato(etiquetas[i], i, Element.ALIGN_LEFT));
                distribucion.addCell(celdaDato(String.valueOf(productos), i, Element.ALIGN_CENTER));
                distribucion.addCell(celdaDato(porcentajeDirectoTexto(pctProductos), i, Element.ALIGN_CENTER));
                distribucion.addCell(celdaDato(String.valueOf(lotes), i, Element.ALIGN_CENTER));
                distribucion.addCell(celdaDato(porcentajeTexto(BigDecimal.valueOf(lotes), BigDecimal.valueOf(totalLotes)), i,
                    Element.ALIGN_CENTER));
                distribucion.addCell(crearCeldaBarraPorcentaje(pctProductos, colores[i]));
            }
            document.add(distribucion);

            agregarTablaRotacion(document, "ROTACIÓN Y PERMANENCIA POR PRODUCTO", reporte.getProductos(), false);
            document.newPage();
            agregarTablaRotacion(document, "ROTACIÓN Y PERMANENCIA POR LOTE", reporte.getLotes(), true);

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            DocumentException de = new DocumentException("Error al generar PDF de rotación y permanencia: " + e.getMessage());
            de.initCause(e);
            throw de;
        }
    }

    // ============================================================
    // 5. PANEL DE INDICADORES GERENCIALES (RF38)
    // ============================================================

    public static byte[] generarPdfIndicadoresGerenciales(IndicadoresGerencialesResponse panel,
                                                          String razonSocial,
                                                          String usuario) throws DocumentException {
        MetadataPdf metadata = metadata(razonSocial, usuario);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4);
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            agregarPiePagina(writer, "Panel de Indicadores Gerenciales", metadata);
            document.open();

            String periodoTexto = "Período: " + fecha(panel.getFechaInicio()) + " al " + fecha(panel.getFechaFin())
                    + (panel.getCategoriaNombre() == null ? "" : " | Categoría: " + panel.getCategoriaNombre());
            agregarEncabezado(document, "INDICADORES GERENCIALES", periodoTexto, metadata);

            IndicadoresGerencialesResponse.ResumenRango rango = panel.getResumenRango();
            IndicadoresGerencialesResponse.KpisFijos kpis = panel.getKpisFijos();
            IndicadoresGerencialesResponse.Vencimientos vencimientos = panel.getVencimientos();
            IndicadoresGerencialesResponse.StockBajo stockBajo = panel.getStockBajo();

            List<String> conclusiones = new ArrayList<>();
            IndicadoresGerencialesResponse.MedioPagoResumen medioPrincipal = null;
            if (panel.getVentasPorMedioPago() != null) {
                for (IndicadoresGerencialesResponse.MedioPagoResumen medio : panel.getVentasPorMedioPago()) {
                    if (medioPrincipal == null
                            || nz(medio.getMonto()).compareTo(nz(medioPrincipal.getMonto())) > 0) {
                        medioPrincipal = medio;
                    }
                }
            }
            if (medioPrincipal != null && nz(medioPrincipal.getMonto()).compareTo(BigDecimal.ZERO) > 0) {
                conclusiones.add("El medio de pago principal fue " + texto(medioPrincipal.getMedioPago(), "N/A")
                        + ", con el " + porcentajeDirectoTexto(medioPrincipal.getPorcentaje())
                        + " de las ventas del período.");
            } else {
                conclusiones.add("No se registraron pagos reales en el período analizado.");
            }
            if (vencimientos != null) {
                conclusiones.add(vencimientos.getProximos30Dias() + " lotes vencen en los próximos "
                        + vencimientos.getUmbral30Dias() + " días y "
                        + vencimientos.getVencidosConStock() + " lotes están vencidos con stock "
                        + "(estado al momento de generar).");
            }
            if (rango != null) {
                conclusiones.add(rango.getMargenPorcentual() == null
                        ? "No se registró margen del período porque no hubo ventas netas."
                        : "La utilidad bruta fue " + dinero(rango.getUtilidadBruta())
                                + ", con un margen de " + porcentajeDirectoTexto(rango.getMargenPorcentual())
                                + " sobre las ventas netas del período.");
            }
            if (stockBajo != null) {
                conclusiones.add(stockBajo.getTotalProductos()
                        + " productos están en o por debajo de su stock mínimo (estado al momento de generar).");
            }
            agregarResumenEjecutivo(document, conclusiones);

            if (kpis != null && rango != null) {
                agregarTarjetas(document, new String[][]{
                    {"Ventas netas de hoy", dinero(kpis.getVentasNetasHoy())},
                    {"Ventas netas del mes", dinero(kpis.getVentasNetasMesCurso())},
                    {"Ventas netas del período", dinero(rango.getVentasNetas())},
                    {"Utilidad bruta", dinero(rango.getUtilidadBruta())}
                });
                agregarTarjetas(document, new String[][]{
                    {"Variación de hoy", variacionTexto(kpis.getVariacionVentasHoyPorcentaje())},
                    {"Variación del mes", variacionTexto(kpis.getVariacionVentasMesPorcentaje())},
                    {"Costo de lo vendido", dinero(rango.getCostoVendido())},
                    {"Margen del período", rango.getMargenPorcentual() == null
                                    ? "Sin ventas" : porcentajeDirectoTexto(rango.getMargenPorcentual())}
                });
                agregarTarjetas(document, new String[][]{
                    {"Transacciones", String.valueOf(rango.getCantidadTransacciones())},
                    {"Ticket promedio", dinero(rango.getTicketPromedio())},
                    {"Devoluciones", dinero(rango.getMontoDevoluciones())},
                    {"Mermas", dinero(rango.getMontoMermas())}
                });
            }

            if (panel.getSerieVentas() != null && !panel.getSerieVentas().isEmpty()) {
                agregarTituloSeccion(document,
                        "EVOLUCIÓN DE VENTAS NETAS (" + texto(panel.getGranularidadSerie(), "serie") + ")");
                PdfPTable tabla = crearTabla(
                    new String[]{"Periodo", "Ventas netas", "Transacciones", "Distribución"},
                    new float[]{1.6f, 1.6f, 1.4f, 2.6f},
                    COLOR_SECUNDARIO
                );
                List<BigDecimal> valores = new ArrayList<>();
                for (IndicadoresGerencialesResponse.PuntoSerie punto : panel.getSerieVentas()) {
                    valores.add(nz(punto.getVentasNetas()));
                }
                BigDecimal maximo = maximoValor(valores);
                int fila = 0;
                for (IndicadoresGerencialesResponse.PuntoSerie punto : panel.getSerieVentas()) {
                    tabla.addCell(celdaDato(texto(punto.getPeriodo(), "—"), fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(dinero(punto.getVentasNetas()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(String.valueOf(punto.getCantidadTransacciones()), fila,
                            Element.ALIGN_CENTER));
                    tabla.addCell(crearCeldaBarra(punto.getVentasNetas(), maximo, COLOR_PRIMARIO));
                    fila++;
                }
                document.add(tabla);
            }

            if (panel.getTopProductos() != null && !panel.getTopProductos().isEmpty()) {
                agregarTituloSeccion(document, "TOP 10 PRODUCTOS MÁS VENDIDOS");
                PdfPTable tabla = crearTabla(
                    new String[]{"Producto", "Unidades", "Importe", "Utilidad bruta"},
                    new float[]{3.2f, 1.2f, 1.6f, 1.6f},
                    COLOR_PRIMARIO
                );
                int fila = 0;
                for (IndicadoresGerencialesResponse.ProductoTop producto : panel.getTopProductos()) {
                    tabla.addCell(celdaDato(texto(producto.getProductoNombre(), "N/A"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(String.valueOf(producto.getUnidadesVendidas()), fila,
                            Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(dinero(producto.getImporte()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(dinero(producto.getUtilidadBruta()), fila, Element.ALIGN_RIGHT));
                    fila++;
                }
                document.add(tabla);
            }

            if (panel.getVentasPorMedioPago() != null && !panel.getVentasPorMedioPago().isEmpty()) {
                agregarTituloSeccion(document, "VENTAS POR MEDIO DE PAGO");
                PdfPTable tabla = crearTabla(
                    new String[]{"Medio de pago", "Monto", "Operaciones", "Participación", "Distribución"},
                    new float[]{1.8f, 1.5f, 1.3f, 1.3f, 1.8f},
                    COLOR_SECUNDARIO
                );
                List<BigDecimal> montos = new ArrayList<>();
                BigDecimal totalPagos = BigDecimal.ZERO;
                for (IndicadoresGerencialesResponse.MedioPagoResumen medio : panel.getVentasPorMedioPago()) {
                    montos.add(nz(medio.getMonto()));
                    totalPagos = totalPagos.add(nz(medio.getMonto()));
                }
                BigDecimal maximo = maximoValor(montos);
                int fila = 0;
                for (IndicadoresGerencialesResponse.MedioPagoResumen medio : panel.getVentasPorMedioPago()) {
                    tabla.addCell(celdaDato(texto(medio.getMedioPago(), "N/A"), fila, Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(dinero(medio.getMonto()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(String.valueOf(medio.getCantidadOperaciones()), fila,
                            Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(porcentajeTexto(medio.getMonto(), totalPagos), fila,
                            Element.ALIGN_CENTER));
                    tabla.addCell(crearCeldaBarra(medio.getMonto(), maximo, COLOR_PRIMARIO));
                    fila++;
                }
                document.add(tabla);
            }

            if (panel.getPagosSimulados() != null && panel.getPagosSimulados().getPorMedioPago() != null
                    && !panel.getPagosSimulados().getPorMedioPago().isEmpty()) {
                agregarTituloSeccion(document, "PAGOS SIMULADOS (NO SUMAN A LAS VENTAS REALES)");
                PdfPTable tabla = crearTabla(
                    new String[]{"Medio de pago", "Monto", "Operaciones", "Participación"},
                    new float[]{2.0f, 1.7f, 1.5f, 1.6f},
                    COLOR_SECUNDARIO
                );
                BigDecimal totalSimulado = nz(panel.getPagosSimulados().getTotal());
                int fila = 0;
                for (IndicadoresGerencialesResponse.MedioPagoResumen medio
                        : panel.getPagosSimulados().getPorMedioPago()) {
                    tabla.addCell(celdaDato("SIMULADO - " + texto(medio.getMedioPago(), "N/A"), fila,
                            Element.ALIGN_LEFT));
                    tabla.addCell(celdaDato(dinero(medio.getMonto()), fila, Element.ALIGN_RIGHT));
                    tabla.addCell(celdaDato(String.valueOf(medio.getCantidadOperaciones()), fila,
                            Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(porcentajeTexto(medio.getMonto(), totalSimulado), fila,
                            Element.ALIGN_CENTER));
                    fila++;
                }
                document.add(tabla);
            }

            if (vencimientos != null) {
                agregarTituloSeccion(document, "PRODUCTOS PRÓXIMOS A VENCER (ESTADO AL MOMENTO DE GENERAR)");
                agregarTarjetas(document, new String[][]{
                    {"Vencen en " + vencimientos.getUmbral30Dias() + " días",
                            String.valueOf(vencimientos.getProximos30Dias())},
                    {"Vencen en " + vencimientos.getUmbral60Dias() + " días",
                            String.valueOf(vencimientos.getProximos60Dias())},
                    {"Vencen en " + vencimientos.getUmbral90Dias() + " días",
                            String.valueOf(vencimientos.getProximos90Dias())},
                    {"Lotes vencidos con stock", String.valueOf(vencimientos.getVencidosConStock())}
                });
                if (vencimientos.getUrgentes() != null && !vencimientos.getUrgentes().isEmpty()) {
                    PdfPTable tabla = crearTabla(
                        new String[]{"Producto", "Lote", "Vencimiento", "Días restantes", "Stock"},
                        new float[]{2.8f, 1.2f, 1.3f, 1.4f, 1.0f},
                        COLOR_PRIMARIO
                    );
                    int fila = 0;
                    for (IndicadoresGerencialesResponse.VencimientoUrgente urgente : vencimientos.getUrgentes()) {
                        tabla.addCell(celdaDato(texto(urgente.getProductoNombre(), "N/A"), fila,
                                Element.ALIGN_LEFT));
                        tabla.addCell(celdaDato(texto(urgente.getLote(), "—"), fila, Element.ALIGN_CENTER));
                        tabla.addCell(celdaDato(fecha(urgente.getFechaVencimiento()), fila,
                                Element.ALIGN_CENTER));
                        tabla.addCell(celdaDato(String.valueOf(urgente.getDiasRestantes()), fila,
                                Element.ALIGN_CENTER));
                        tabla.addCell(celdaDato(String.valueOf(urgente.getStock()), fila, Element.ALIGN_CENTER));
                        fila++;
                    }
                    document.add(tabla);
                }
            }

            if (stockBajo != null) {
                agregarTituloSeccion(document,
                        "STOCK BAJO (ESTADO AL MOMENTO DE GENERAR) — " + stockBajo.getTotalProductos()
                                + " productos en o bajo el mínimo");
                if (stockBajo.getCriticos() != null && !stockBajo.getCriticos().isEmpty()) {
                    PdfPTable tabla = crearTabla(
                        new String[]{"Producto", "Stock", "Stock mínimo"},
                        new float[]{4.2f, 1.5f, 1.8f},
                        COLOR_SECUNDARIO
                    );
                    int fila = 0;
                    for (IndicadoresGerencialesResponse.StockCritico critico : stockBajo.getCriticos()) {
                        tabla.addCell(celdaDato(texto(critico.getProductoNombre(), "N/A"), fila,
                                Element.ALIGN_LEFT));
                        tabla.addCell(celdaDato(String.valueOf(critico.getStock()), fila, Element.ALIGN_CENTER));
                        tabla.addCell(celdaDato(String.valueOf(critico.getStockMinimo()), fila,
                                Element.ALIGN_CENTER));
                        fila++;
                    }
                    document.add(tabla);
                }
            }

            agregarTituloSeccion(document, "INDICADORES DE ROTACIÓN");
            IndicadoresGerencialesResponse.RotacionIndicadores rotacion = panel.getRotacion();
            if (rotacion == null || !rotacion.isDisponible()) {
                document.add(new Paragraph(texto(rotacion == null ? null : rotacion.getMotivo(),
                        "Indicadores de rotación no disponibles."), FUENTE_NORMAL));
            } else {
                PdfPTable tabla = crearTabla(
                    new String[]{"Rotación", "Productos", "% productos", "Lotes", "% lotes"},
                    new float[]{1.6f, 1.4f, 1.8f, 1.4f, 1.8f},
                    COLOR_PRIMARIO
                );
                String[][] conteos = {
                    {"Alta", String.valueOf(rotacion.getProductosAlta()),
                            porcentajeDirectoTexto(rotacion.getPorcentajeProductosAlta()),
                            String.valueOf(rotacion.getLotesAlta()),
                            porcentajeDirectoTexto(rotacion.getPorcentajeLotesAlta())},
                    {"Media", String.valueOf(rotacion.getProductosMedia()),
                            porcentajeDirectoTexto(rotacion.getPorcentajeProductosMedia()),
                            String.valueOf(rotacion.getLotesMedia()),
                            porcentajeDirectoTexto(rotacion.getPorcentajeLotesMedia())},
                    {"Baja", String.valueOf(rotacion.getProductosBaja()),
                            porcentajeDirectoTexto(rotacion.getPorcentajeProductosBaja()),
                            String.valueOf(rotacion.getLotesBaja()),
                            porcentajeDirectoTexto(rotacion.getPorcentajeLotesBaja())}
                };
                int fila = 0;
                for (String[] conteo : conteos) {
                    tabla.addCell(crearCeldaRotacion(conteo[0]));
                    tabla.addCell(celdaDato(conteo[1], fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(conteo[2], fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(conteo[3], fila, Element.ALIGN_CENTER));
                    tabla.addCell(celdaDato(conteo[4], fila, Element.ALIGN_CENTER));
                    fila++;
                }
                document.add(tabla);

                if (rotacion.getMasDiasSinVentas() != null && !rotacion.getMasDiasSinVentas().isEmpty()) {
                    agregarTituloSeccion(document, "PRODUCTOS CON MÁS DÍAS SIN VENTAS");
                    PdfPTable tablaTop = crearTabla(
                        new String[]{"Producto", "Lote", "Días sin ventas", "Rotación", "Última venta"},
                        new float[]{3.0f, 1.2f, 1.5f, 1.3f, 1.8f},
                        COLOR_SECUNDARIO
                    );
                    int filaTop = 0;
                    for (IndicadoresGerencialesResponse.ItemMasDiasSinVentas item : rotacion.getMasDiasSinVentas()) {
                        tablaTop.addCell(celdaDato(texto(item.getProductoNombre(), "N/A"), filaTop,
                                Element.ALIGN_LEFT));
                        tablaTop.addCell(celdaDato(texto(item.getLote(), "—"), filaTop, Element.ALIGN_CENTER));
                        tablaTop.addCell(celdaDato(item.getDiasSinVentas() == null ? "—"
                                : String.valueOf(item.getDiasSinVentas()), filaTop, Element.ALIGN_CENTER));
                        tablaTop.addCell(crearCeldaRotacion(item.getRotacion()));
                        tablaTop.addCell(celdaDato(fechaHora(item.getUltimaVenta()), filaTop,
                                Element.ALIGN_CENTER));
                        filaTop++;
                    }
                    document.add(tablaTop);
                }
            }

            if (panel.isHayPagosSimulados() || panel.isFacturacionSimulada()) {
                Paragraph nota = new Paragraph(
                        "Nota: el sistema se encuentra en modo de prueba de facturación (RF33 simulado) "
                                + "y/o se registraron pagos simulados (RF35) en el período. Los pagos "
                                + "simulados se informan aparte y no suman a las ventas reales.",
                        FUENTE_NORMAL);
                nota.setSpacingBefore(10);
                document.add(nota);
            }

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            DocumentException de = new DocumentException(
                    "Error al generar PDF de indicadores gerenciales: " + e.getMessage());
            de.initCause(e);
            throw de;
        }
    }

    private static void agregarTablaRotacion(Document document, String titulo,
                                             List<ReporteRotacionPermanenciaResponse.ItemRotacion> items,
                                             boolean porLote) throws DocumentException {
        agregarTituloSeccion(document, titulo);
        if (items == null || items.isEmpty()) {
            document.add(new Paragraph("No se registraron datos para este apartado.", FUENTE_NORMAL));
            return;
        }

        String[] headers = porLote
                ? new String[]{"Producto", "Lote", "Categoría", "Ingreso", "Unidades", "Unid./día",
                               "Días almac.", "Días sin ventas", "Rotación"}
                : new String[]{"Producto", "Categoría", "Unidades", "Unid./día", "Días almac.",
                               "Última venta", "Días sin ventas", "Rotación"};
        float[] widths = porLote
                ? new float[]{2.6f, 1.1f, 1.5f, 1.1f, 0.9f, 1.3f, 1.0f, 1.2f, 1.1f}
                : new float[]{3.0f, 1.6f, 1.0f, 1.5f, 1.2f, 1.6f, 1.3f, 1.1f};
        PdfPTable tabla = crearTabla(headers, widths, COLOR_SECUNDARIO);

        BigDecimal maximoActividad = BigDecimal.ZERO;
        for (ReporteRotacionPermanenciaResponse.ItemRotacion item : items) {
            BigDecimal actividad = nz(item.getUnidadesPorDia());
            if (actividad.compareTo(maximoActividad) > 0) {
                maximoActividad = actividad;
            }
        }
        if (maximoActividad.compareTo(BigDecimal.ZERO) <= 0) {
            maximoActividad = BigDecimal.ONE;
        }

        int fila = 0;
        for (ReporteRotacionPermanenciaResponse.ItemRotacion item : items) {
            if (porLote) {
                tabla.addCell(celdaDato(texto(item.getProductoNombre(), "N/A"), fila, Element.ALIGN_LEFT));
                tabla.addCell(celdaDato(texto(item.getLote(), "—"), fila, Element.ALIGN_CENTER));
                tabla.addCell(celdaDato(texto(item.getCategoriaNombre(), "N/A"), fila, Element.ALIGN_LEFT));
                tabla.addCell(celdaDato(fecha(item.getFechaIngreso()), fila, Element.ALIGN_CENTER));
            } else {
                tabla.addCell(celdaDato(texto(item.getProductoNombre(), "N/A"), fila, Element.ALIGN_LEFT));
                tabla.addCell(celdaDato(texto(item.getCategoriaNombre(), "N/A"), fila, Element.ALIGN_LEFT));
            }
            tabla.addCell(celdaDato(String.valueOf(item.getUnidadesVendidas()), fila, Element.ALIGN_CENTER));
            tabla.addCell(crearCeldaActividad(item.getUnidadesPorDia(), maximoActividad, fila));
            tabla.addCell(celdaDato(String.valueOf(item.getDiasAlmacenado()), fila, Element.ALIGN_CENTER));
            if (!porLote) {
                tabla.addCell(celdaDato(fechaHora(item.getUltimaVenta()), fila, Element.ALIGN_CENTER));
            }
            String diasSinVentas = item.getDiasSinVentas() == null
                    ? "Sin ventas" : String.valueOf(item.getDiasSinVentas());
            tabla.addCell(celdaDato(diasSinVentas, fila, Element.ALIGN_CENTER));
            tabla.addCell(crearCeldaRotacion(item.getRotacion()));
            fila++;
        }
        document.add(tabla);
    }
}
