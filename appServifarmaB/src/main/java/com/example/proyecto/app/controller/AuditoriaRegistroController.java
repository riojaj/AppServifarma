package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.response.AuditoriaPaginaResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Endpoints de solo lectura para la bitácora inmutable de auditoría (RF34).
 * No se exponen operaciones de edición ni eliminación.
 */
@Slf4j
@RestController
@RequestMapping("/api/auditoria/registros")
@RequiredArgsConstructor
@Tag(name = "Bitácora de auditoría", description = "Consulta de la bitácora inmutable de acciones críticas (RF34)")
@PreAuthorize("hasRole('ADMIN')")
public class AuditoriaRegistroController {

    private final AuditoriaRegistroService auditoriaRegistroService;

    @GetMapping
    @Operation(summary = "Consulta la bitácora de auditoría con filtros y paginación")
    public ResponseEntity<AuditoriaPaginaResponse> consultar(
            @Parameter(description = "ID del usuario que realizó la acción")
            @RequestParam(required = false) Integer usuarioId,
            @Parameter(description = "Acción auditada")
            @RequestParam(required = false) AuditoriaEvento.Accion accion,
            @Parameter(description = "Fecha y hora de inicio (formato ISO: yyyy-MM-ddTHH:mm:ss)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
            @Parameter(description = "Fecha y hora de fin (formato ISO: yyyy-MM-ddTHH:mm:ss)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fin,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        log.debug("Consulta de bitácora: usuario={}, accion={}, inicio={}, fin={}, pagina={}, tamano={}",
                usuarioId, accion, inicio, fin, pagina, tamano);
        return ResponseEntity.ok(
                auditoriaRegistroService.consultar(usuarioId, accion, inicio, fin, pagina, tamano));
    }

    @GetMapping("/acciones")
    @Operation(summary = "Lista las acciones auditables disponibles")
    public ResponseEntity<List<String>> listarAcciones() {
        List<String> acciones = Arrays.stream(AuditoriaEvento.Accion.values())
                .map(Enum::name)
                .toList();
        return ResponseEntity.ok(acciones);
    }

    @GetMapping("/retencion")
    @Operation(summary = "Obtiene los años de retención configurados")
    public ResponseEntity<Map<String, Integer>> obtenerRetencion() {
        return ResponseEntity.ok(Map.of("aniosRetencion", auditoriaRegistroService.obtenerAniosRetencion()));
    }
}
