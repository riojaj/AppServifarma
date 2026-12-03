package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.DevolucionRequest;
import com.example.proyecto.app.dto.response.DevolucionPaginaResponse;
import com.example.proyecto.app.dto.response.DevolucionResponse;
import com.example.proyecto.app.dto.response.VentaDevolucionDisponibleResponse;
import com.example.proyecto.app.service.DevolucionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * Endpoints de gestión de devoluciones y anulación de ventas (RF32).
 * La solicitud puede realizarla cualquier usuario que pueda vender; la
 * ejecución exige la autorización de un administrador validada en el servicio.
 */
@Slf4j
@RestController
@RequestMapping("/api/devoluciones")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
public class DevolucionController {

    private final DevolucionService devolucionService;

    @PostMapping
    public ResponseEntity<DevolucionResponse> registrarDevolucion(
            @Valid @RequestBody DevolucionRequest request) {
        log.debug("Solicitud de devolución para la venta ID: {}", request.getVentaId());
        DevolucionResponse response = devolucionService.registrarDevolucion(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<DevolucionPaginaResponse> listarDevoluciones(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fin,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Integer productoId,
            @RequestParam(required = false) Integer usuarioId,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        log.debug("Listando devoluciones con filtros");
        return ResponseEntity.ok(devolucionService.listarDevoluciones(
                inicio, fin, estado, productoId, usuarioId, pagina, tamano));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DevolucionResponse> obtenerDevolucion(@PathVariable Integer id) {
        log.debug("Solicitud de detalle de devolución ID: {}", id);
        return ResponseEntity.ok(devolucionService.obtenerDevolucionPorId(id));
    }

    @GetMapping("/venta/{ventaId}")
    public ResponseEntity<VentaDevolucionDisponibleResponse> consultarVentaParaDevolucion(
            @PathVariable Integer ventaId) {
        log.debug("Consulta de venta para devolución ID: {}", ventaId);
        return ResponseEntity.ok(devolucionService.consultarVentaParaDevolucion(ventaId));
    }
}
