package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.response.AnalisisEstadisticasResponse;
import com.example.proyecto.app.dto.response.EstadisticasVentasResponse;
import com.example.proyecto.app.dto.response.ReporteDigemitResponse;
import com.example.proyecto.app.dto.response.ReporteRentabilidadResponse;
import com.example.proyecto.app.dto.response.ReporteRotacionPermanenciaResponse;
import com.example.proyecto.app.service.EstadisticaService;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.service.ReporteService;
import com.example.proyecto.app.util.ReporteCsvGenerator;
import com.example.proyecto.app.util.ReporteExcelGenerator;
import com.example.proyecto.app.util.ReportePdfGenerator;
import com.example.proyecto.app.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Slf4j
@RestController
@RequestMapping("/api/reportes")
@RequiredArgsConstructor
@Tag(name = "Reportes", description = "Endpoints para generación de reportes y estadísticas")
@PreAuthorize("hasRole('ADMIN')") // Solo administradores pueden acceder a reportes
public class ReporteController {

    private final ReporteService reporteService;
    private final EstadisticaService estadisticaService;
    private final ParametroSistemaService parametroSistemaService;
    private final SecurityUtils securityUtils;

    // ==============================
    // REPORTE DIGEMIT
    // ==============================

    @GetMapping("/digemit/json")
    @Operation(summary = "Obtiene el reporte mensual DIGEMIT en JSON",
               description = "Devuelve los mismos datos usados por los archivos oficiales para la vista previa")
    public ResponseEntity<ReporteDigemitResponse> obtenerReporteDigemitJson(
            @Parameter(description = "Mes del reporte (formato: YYYY-MM)", example = "2025-06")
            @RequestParam String mes) {
        log.info("Solicitud de vista previa DIGEMIT para mes: {}", mes);
        return ResponseEntity.ok(reporteService.generarReporteDigemit(mes));
    }

    @GetMapping("/digemit")
    @Operation(summary = "Genera reporte mensual DIGEMIT", 
               description = "Exporta reporte de productos, lotes y vencimientos en formato Excel, PDF o CSV")
    public ResponseEntity<byte[]> generarReporteDigemit(
            @Parameter(description = "Mes del reporte (formato: YYYY-MM)", example = "2025-06")
            @RequestParam String mes,
            
            @Parameter(description = "Formato de salida: excel, pdf o csv", example = "excel")
            @RequestParam(defaultValue = "excel") String formato) {

        log.info("Solicitud de reporte DIGEMIT para mes: {}, formato: {}", mes, formato);

        ReporteDigemitResponse reporte = reporteService.generarReporteDigemit(mes);

        try {
            byte[] bytes;
            String filename;
            MediaType mediaType;

            switch (formato.toLowerCase()) {
                case "pdf":
                    bytes = ReportePdfGenerator.generarPdfDigemit(reporte);
                    filename = "reporte_digemit_" + mes + ".pdf";
                    mediaType = MediaType.APPLICATION_PDF;
                    break;
                case "csv":
                    bytes = ReporteCsvGenerator.generarCsvDigemit(reporte);
                    filename = "reporte_digemit_" + mes + ".csv";
                    mediaType = new MediaType("text", "csv");
                    break;
                case "excel":
                default:
                    bytes = ReporteExcelGenerator.generarExcelDigemit(reporte);
                    filename = "reporte_digemit_" + mes + ".xlsx";
                    mediaType = MediaType.APPLICATION_OCTET_STREAM;
                    break;
            }

            return buildFileResponse(bytes, filename, mediaType);

        } catch (Exception e) {
            log.error("Error al generar reporte DIGEMIT: {}", e.getMessage(), e);
            throw new RuntimeException("Error al generar el reporte: " + e.getMessage(), e);
        }
    }

    // ==============================
    // REPORTE DE RENTABILIDAD
    // ==============================
    
    @GetMapping("/rentabilidad/json")
    @Operation(summary = "Obtiene datos de rentabilidad en JSON",
               description = "Retorna los datos de rentabilidad en formato JSON para el frontend")
    public ResponseEntity<ReporteRentabilidadResponse> obtenerRentabilidadJson(
            @Parameter(description = "Fecha de inicio (formato: yyyy-MM-dd)", example = "2025-06-01")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            
            @Parameter(description = "Fecha de fin (formato: yyyy-MM-dd)", example = "2025-06-30")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {
        
        log.info("Solicitud de datos de rentabilidad JSON desde {} hasta {}", inicio, fin);
        ReporteRentabilidadResponse reporte = reporteService.generarReporteRentabilidadDetallado(inicio, fin);
        return ResponseEntity.ok(reporte);
    }

    @GetMapping("/rentabilidad")
    @Operation(summary = "Genera reporte de rentabilidad real",
               description = "Exporta reporte de rentabilidad descontando mermas y costos de compra")
    public ResponseEntity<byte[]> generarReporteRentabilidad(
            @Parameter(description = "Fecha de inicio (formato: yyyy-MM-dd)", example = "2025-06-01")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            
            @Parameter(description = "Fecha de fin (formato: yyyy-MM-dd)", example = "2025-06-30")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
            
            @Parameter(description = "Formato de salida: excel, pdf o csv", example = "excel")
            @RequestParam(defaultValue = "excel") String formato) {

        log.info("Solicitud de reporte de rentabilidad desde {} hasta {}, formato: {}", inicio, fin, formato);

        ReporteRentabilidadResponse reporte = reporteService.generarReporteRentabilidad(inicio, fin);

        try {
            byte[] bytes;
            String filename = "rentabilidad_" + inicio + "_" + fin;
            MediaType mediaType;

            switch (formato.toLowerCase()) {
                case "pdf":
                    bytes = ReportePdfGenerator.generarPdfRentabilidad(reporte, razonSocial(), usuarioActual());
                    filename += ".pdf";
                    mediaType = MediaType.APPLICATION_PDF;
                    break;
                case "csv":
                    bytes = ReporteCsvGenerator.generarCsvRentabilidad(reporte);
                    filename += ".csv";
                    mediaType = new MediaType("text", "csv");
                    break;
                case "excel":
                default:
                    bytes = ReporteExcelGenerator.generarExcelRentabilidad(reporte);
                    filename += ".xlsx";
                    mediaType = MediaType.APPLICATION_OCTET_STREAM;
                    break;
            }

            return buildFileResponse(bytes, filename, mediaType);

        } catch (Exception e) {
            log.error("Error al generar reporte de rentabilidad: {}", e.getMessage(), e);
            throw new RuntimeException("Error al generar el reporte: " + e.getMessage(), e);
        }
    }

    // ==============================
    // ESTADÍSTICAS DE VENTAS (RANGO DE FECHAS)
    // ==============================

    @GetMapping("/estadisticas")
    @Operation(summary = "Genera estadísticas de ventas por período",
               description = "Exporta estadísticas de ventas con distribución por pago, top productos y tendencia")
    public ResponseEntity<byte[]> generarEstadisticasVentas(
            @Parameter(description = "Fecha y hora de inicio (formato: yyyy-MM-ddTHH:mm:ss)", example = "2025-06-01T00:00:00")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
            
            @Parameter(description = "Fecha y hora de fin (formato: yyyy-MM-ddTHH:mm:ss)", example = "2025-06-30T23:59:59")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fin,
            
            @Parameter(description = "Formato de salida: excel, pdf o csv", example = "excel")
            @RequestParam(defaultValue = "excel") String formato) {

        log.info("Solicitud de estadísticas de ventas desde {} hasta {}, formato: {}", inicio, fin, formato);

        EstadisticasVentasResponse estadisticas = reporteService.generarEstadisticasVentas(inicio, fin);

        try {
            byte[] bytes;
            String filename = "estadisticas_ventas_" + inicio.format(DateTimeFormatter.ofPattern("yyyyMMdd")) +
                              "_" + fin.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
            MediaType mediaType;

            switch (formato.toLowerCase()) {
                case "pdf":
                    bytes = ReportePdfGenerator.generarPdfEstadisticas(estadisticas, razonSocial(), usuarioActual());
                    filename += ".pdf";
                    mediaType = MediaType.APPLICATION_PDF;
                    break;
                case "csv":
                    bytes = ReporteCsvGenerator.generarCsvEstadisticas(estadisticas);
                    filename += ".csv";
                    mediaType = new MediaType("text", "csv");
                    break;
                case "excel":
                default:
                    bytes = ReporteExcelGenerator.generarExcelEstadisticas(estadisticas);
                    filename += ".xlsx";
                    mediaType = MediaType.APPLICATION_OCTET_STREAM;
                    break;
            }

            return buildFileResponse(bytes, filename, mediaType);

        } catch (Exception e) {
            log.error("Error al generar estadísticas de ventas: {}", e.getMessage(), e);
            throw new RuntimeException("Error al generar el reporte: " + e.getMessage(), e);
        }
    }

    // ==============================
    // ESTADÍSTICAS DE VENTAS POR PERÍODO (DIA/SEMANA/MES)
    // ==============================

    @GetMapping("/estadisticas/periodo")
    @Operation(summary = "Genera estadísticas de ventas por período (día, semana, mes)",
               description = "Exporta estadísticas basadas en un período relativo")
    public ResponseEntity<byte[]> generarEstadisticasPorPeriodo(
            @Parameter(description = "Tipo de período: dia, semana o mes", example = "mes")
            @RequestParam String periodo,
            
            @Parameter(description = "Fecha de referencia (formato: yyyy-MM-dd)", example = "2025-06-15")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaReferencia,
            
            @Parameter(description = "Formato de salida: excel, pdf o csv", example = "excel")
            @RequestParam(defaultValue = "excel") String formato) {

        log.info("Solicitud de estadísticas de ventas por período: {}, fecha: {}, formato: {}",
                periodo, fechaReferencia, formato);

        EstadisticasVentasResponse estadisticas = reporteService.generarEstadisticasPorPeriodo(periodo, fechaReferencia);

        try {
            byte[] bytes;
            String filename = "estadisticas_" + periodo + "_" + fechaReferencia;
            MediaType mediaType;

            switch (formato.toLowerCase()) {
                case "pdf":
                    bytes = ReportePdfGenerator.generarPdfEstadisticas(estadisticas, razonSocial(), usuarioActual());
                    filename += ".pdf";
                    mediaType = MediaType.APPLICATION_PDF;
                    break;
                case "csv":
                    bytes = ReporteCsvGenerator.generarCsvEstadisticas(estadisticas);
                    filename += ".csv";
                    mediaType = new MediaType("text", "csv");
                    break;
                case "excel":
                default:
                    bytes = ReporteExcelGenerator.generarExcelEstadisticas(estadisticas);
                    filename += ".xlsx";
                    mediaType = MediaType.APPLICATION_OCTET_STREAM;
                    break;
            }

            return buildFileResponse(bytes, filename, mediaType);

        } catch (Exception e) {
            log.error("Error al generar estadísticas por período: {}", e.getMessage(), e);
            throw new RuntimeException("Error al generar el reporte: " + e.getMessage(), e);
        }
    }

    @GetMapping("/estadisticas/analisis/pdf")
    @Operation(summary = "Genera el análisis de estadísticas en PDF",
               description = "Exporta el análisis comparativo de ventas con resumen ejecutivo y tablas")
    public ResponseEntity<byte[]> exportarAnalisisEstadisticasPdf(
            @Parameter(description = "Fecha de inicio (formato: yyyy-MM-dd)", example = "2025-06-01")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,

            @Parameter(description = "Fecha de fin (formato: yyyy-MM-dd)", example = "2025-06-30")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin) {

        log.info("Solicitud de análisis de estadísticas PDF desde {} hasta {}", inicio, fin);
        AnalisisEstadisticasResponse analisis = estadisticaService.obtenerAnalisis(inicio, fin);
        try {
            byte[] bytes = ReportePdfGenerator.generarPdfAnalisisEstadisticas(
                    analisis, razonSocial(), usuarioActual());
            String filename = "estadisticas_" + inicio + "_al_" + fin + ".pdf";
            return buildFileResponse(bytes, filename, MediaType.APPLICATION_PDF);
        } catch (Exception e) {
            log.error("Error al generar análisis de estadísticas PDF: {}", e.getMessage(), e);
            throw new RuntimeException("Error al generar el reporte: " + e.getMessage(), e);
        }
    }

    // ==============================
    // REPORTE DE ROTACIÓN Y PERMANENCIA (RF15)
    // ==============================

    @GetMapping("/rotacion-permanencia/json")
    @Operation(summary = "Obtiene el reporte de rotación y permanencia en JSON",
               description = "Devuelve unidades vendidas, días almacenado y rotación por producto y por lote")
    public ResponseEntity<ReporteRotacionPermanenciaResponse> obtenerRotacionPermanenciaJson(
            @Parameter(description = "Fecha de inicio (formato: yyyy-MM-dd)", example = "2025-12-01")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,

            @Parameter(description = "Fecha de fin (formato: yyyy-MM-dd)", example = "2026-11-30")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,

            @Parameter(description = "ID de categoría (opcional)", example = "3")
            @RequestParam(required = false) Integer categoriaId,

            @Parameter(description = "Número de página (base 0)", example = "0")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Filas por página (1 a 200)", example = "10")
            @RequestParam(defaultValue = "10") int size,

            @Parameter(description = "Orden: campo,dirección (asc o desc)", example = "unidadesVendidas,desc")
            @RequestParam(defaultValue = "productoNombre,asc") String orden) {

        log.info("Solicitud paginada de rotación y permanencia desde {} hasta {}, categoría {}, página {}, tamaño {}",
                inicio, fin, categoriaId, page, size);
        return ResponseEntity.ok(reporteService.generarReporteRotacionPermanenciaPaginado(
                inicio, fin, categoriaId, page, size, orden));
    }

    @GetMapping("/rotacion-permanencia/pdf")
    @Operation(summary = "Exporta el reporte de rotación y permanencia a PDF")
    public ResponseEntity<byte[]> exportarRotacionPermanenciaPdf(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
            @RequestParam(required = false) Integer categoriaId) {

        log.info("Solicitud de rotación y permanencia PDF desde {} hasta {}", inicio, fin);
        ReporteRotacionPermanenciaResponse reporte =
                reporteService.generarReporteRotacionPermanencia(inicio, fin, categoriaId);
        try {
            byte[] bytes = ReportePdfGenerator.generarPdfRotacionPermanencia(reporte, razonSocial(), usuarioActual());
            String filename = "rotacion_permanencia_" + inicio + "_" + fin + ".pdf";
            return buildFileResponse(bytes, filename, MediaType.APPLICATION_PDF);
        } catch (Exception e) {
            log.error("Error al generar PDF de rotación y permanencia: {}", e.getMessage(), e);
            throw new RuntimeException("Error al generar el reporte: " + e.getMessage(), e);
        }
    }

    @GetMapping("/rotacion-permanencia/excel")
    @Operation(summary = "Exporta el reporte de rotación y permanencia a Excel")
    public ResponseEntity<byte[]> exportarRotacionPermanenciaExcel(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin,
            @RequestParam(required = false) Integer categoriaId) {

        log.info("Solicitud de rotación y permanencia Excel desde {} hasta {}", inicio, fin);
        ReporteRotacionPermanenciaResponse reporte =
                reporteService.generarReporteRotacionPermanencia(inicio, fin, categoriaId);
        try {
            byte[] bytes = ReporteExcelGenerator.generarExcelRotacionPermanencia(reporte);
            String filename = "rotacion_permanencia_" + inicio + "_" + fin + ".xlsx";
            return buildFileResponse(bytes, filename, MediaType.APPLICATION_OCTET_STREAM);
        } catch (Exception e) {
            log.error("Error al generar Excel de rotación y permanencia: {}", e.getMessage(), e);
            throw new RuntimeException("Error al generar el reporte: " + e.getMessage(), e);
        }
    }

    // ==============================
    // MÉTODO AUXILIAR PARA CONSTRUIR RESPUESTA
    // ==============================

    private String razonSocial() {
        String razonSocial = parametroSistemaService.obtenerValorPorClave("RAZON_SOCIAL");
        return razonSocial == null || razonSocial.isBlank() ? "ServiFarma" : razonSocial;
    }

    private String usuarioActual() {
        var usuario = securityUtils.getUsuarioAutenticado();
        String nombreCompleto = usuario.getNombreCompleto();
        return nombreCompleto == null || nombreCompleto.isBlank() ? usuario.getUsuario() : nombreCompleto;
    }

    private ResponseEntity<byte[]> buildFileResponse(byte[] bytes, String filename, MediaType mediaType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentLength(bytes.length);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"");

        return ResponseEntity.ok()
                .headers(headers)
                .body(bytes);
    }
}