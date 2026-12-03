package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.IdsAlertasRequest;
import com.example.proyecto.app.dto.response.AlertasPaginaResponse;
import com.example.proyecto.app.dto.response.AlertasResumenResponse;
import com.example.proyecto.app.service.AlertaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Centro unificado de alertas del sistema (RF06, absorbe RF30).
 * La visibilidad por rol se resuelve en el servicio.
 */
@Slf4j
@RestController
@RequestMapping("/api/alertas")
@RequiredArgsConstructor
@Tag(name = "Alertas", description = "Bandeja única de alertas del sistema (RF06)")
public class AlertaController {

    private final AlertaService alertaService;

    @GetMapping
    @Operation(summary = "Lista alertas visibles con filtros, búsqueda y paginación")
    public ResponseEntity<AlertasPaginaResponse> listar(
            @RequestParam(required = false) String severidad,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String busqueda,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        log.debug("Consulta de alertas: severidad={}, estado={}, tipo={}, pagina={}, tamano={}",
                severidad, estado, tipo, pagina, tamano);
        return ResponseEntity.ok(
                alertaService.listar(severidad, estado, tipo, busqueda, pagina, tamano));
    }

    @GetMapping("/resumen")
    @Operation(summary = "Conteo de alertas nuevas por severidad y últimas alertas")
    public ResponseEntity<AlertasResumenResponse> resumen(
            @RequestParam(defaultValue = "5") int limite) {
        return ResponseEntity.ok(alertaService.resumen(limite));
    }

    @PatchMapping("/{id}/leer")
    @Operation(summary = "Marca una alerta como leída")
    public ResponseEntity<Void> marcarLeida(@PathVariable Integer id) {
        alertaService.marcarLeida(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/leer")
    @Operation(summary = "Marca varias alertas como leídas")
    public ResponseEntity<Void> marcarLeidas(@Valid @RequestBody IdsAlertasRequest request) {
        alertaService.marcarLeidas(request.getIds());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/leer-todas")
    @Operation(summary = "Marca todas las alertas visibles como leídas")
    public ResponseEntity<Void> marcarTodasLeidas() {
        alertaService.marcarTodasLeidas();
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/resolver")
    @Operation(summary = "Resuelve una alerta (solo administrador)")
    public ResponseEntity<Void> resolver(@PathVariable Integer id) {
        alertaService.resolver(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/resolver")
    @Operation(summary = "Resuelve varias alertas (solo administrador)")
    public ResponseEntity<Void> resolverVarias(@Valid @RequestBody IdsAlertasRequest request) {
        alertaService.resolver(request.getIds());
        return ResponseEntity.noContent().build();
    }
}
