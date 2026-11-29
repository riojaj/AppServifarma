package com.example.proyecto.app.controller;

import com.example.proyecto.app.service.AuditoriaResumenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/auditoria")
@RequiredArgsConstructor
@Tag(name = "Auditoría", description = "Resumen de actividad del módulo de auditoría")
@PreAuthorize("hasRole('ADMIN')")
public class AuditoriaResumenController {

    private final AuditoriaResumenService auditoriaResumenService;

    @GetMapping("/resumen-actividad")
    @Operation(summary = "Obtiene resumen de actividad del sistema",
               description = "Retorna métricas consolidadas de actividad en un rango de fechas")
    public ResponseEntity<Map<String, Object>> obtenerResumenActividad(
            @Parameter(description = "Fecha y hora de inicio (formato: yyyy-MM-ddTHH:mm:ss)", example = "2025-06-01T00:00:00")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
            @Parameter(description = "Fecha y hora de fin (formato: yyyy-MM-ddTHH:mm:ss)", example = "2025-06-30T23:59:59")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fin) {
        log.debug("Solicitud de resumen de actividad entre {} y {}", inicio, fin);
        Map<String, Object> resumen = auditoriaResumenService.obtenerResumenActividad(inicio, fin);
        return ResponseEntity.ok(resumen);
    }
}
