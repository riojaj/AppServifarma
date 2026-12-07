package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.response.IndicadoresGerencialesResponse;
import com.example.proyecto.app.service.IndicadoresGerencialesService;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Panel de indicadores gerenciales (RF38). Endpoint nuevo y separado del
 * dashboard actual de estadísticas: solo rol administrador, para no exponer
 * datos financieros a otros roles ni cambiar lo que ven hoy.
 */
@Slf4j
@RestController
@RequestMapping("/api/dashboard-gerencial")
@RequiredArgsConstructor
@Tag(name = "Indicadores gerenciales", description = "Panel consolidado de indicadores para gerencia (RF38)")
@PreAuthorize("hasRole('ADMIN')")
public class IndicadoresGerencialesController {

    private final IndicadoresGerencialesService indicadoresGerencialesService;

    @GetMapping
    @Operation(summary = "Obtiene el panel consolidado de indicadores gerenciales",
            description = "KPI de hoy y del mes, resumen del rango, serie de ventas, top 10, ventas por medio de pago, "
                    + "vencimientos y stock bajo (foto actual) y rotación (RF15). Solo administrador.")
    public ResponseEntity<IndicadoresGerencialesResponse> obtenerIndicadores(
            @Parameter(description = "Fecha de inicio (yyyy-MM-dd). Por defecto: primer día del mes actual (America/Lima)",
                    example = "2026-12-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @Parameter(description = "Fecha de fin inclusive (yyyy-MM-dd). Por defecto: hoy (America/Lima)",
                    example = "2026-12-07")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @Parameter(description = "ID de categoría (opcional)", example = "3")
            @RequestParam(required = false) Integer categoriaId,
            @Parameter(description = "Categoría opcional como ID numérico o nombre exacto; complementa a categoriaId",
                    example = "Analgésicos")
            @RequestParam(required = false) String categoria) {
        log.info("Solicitud del panel gerencial (RF38) desde {} hasta {}, categoriaId={}, categoria={}",
                fechaInicio, fechaFin, categoriaId, categoria);
        return ResponseEntity.ok(indicadoresGerencialesService.obtenerIndicadores(
                fechaInicio, fechaFin, categoriaId, categoria));
    }

    @GetMapping("/pdf")
    @Operation(summary = "Exporta el panel de indicadores gerenciales a PDF",
            description = "Genera el PDF desde el backend con los mismos datos y filtros del panel. "
                    + "La exportación se registra en auditoría (RF34). Solo administrador.")
    public ResponseEntity<byte[]> exportarIndicadoresPdf(
            @Parameter(description = "Fecha de inicio (yyyy-MM-dd)", example = "2026-12-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @Parameter(description = "Fecha de fin inclusive (yyyy-MM-dd)", example = "2026-12-07")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @Parameter(description = "ID de categoría (opcional)", example = "3")
            @RequestParam(required = false) Integer categoriaId,
            @Parameter(description = "Categoría opcional como ID numérico o nombre exacto", example = "Analgésicos")
            @RequestParam(required = false) String categoria) {
        log.info("Solicitud de PDF del panel gerencial (RF38) desde {} hasta {}, categoriaId={}, categoria={}",
                fechaInicio, fechaFin, categoriaId, categoria);
        byte[] bytes = indicadoresGerencialesService.generarPdfIndicadores(
                fechaInicio, fechaFin, categoriaId, categoria);
        LocalDate hoy = LocalDate.now(ZoneId.of("America/Lima"));
        LocalDate inicio = fechaInicio == null ? hoy.withDayOfMonth(1) : fechaInicio;
        LocalDate fin = fechaFin == null ? hoy : fechaFin;
        String filename = "indicadores_gerenciales_" + inicio + "_" + fin + ".pdf";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentLength(bytes.length);
        headers.set(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"");
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
