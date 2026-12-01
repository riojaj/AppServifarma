package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.IniciarCobroRequest;
import com.example.proyecto.app.dto.response.CobroPagoResponse;
import com.example.proyecto.app.service.PasarelaPagoService;
import com.example.proyecto.app.service.VentaPagoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Endpoints de la pasarela de pagos simulada (solo desarrollo/demostración).
 * Solo accesible para los roles que cobran en el POS.
 */
@Slf4j
@RestController
@RequestMapping("/api/pagos-simulados")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
public class PasarelaPagoController {

    private final PasarelaPagoService pasarelaPagoService;
    private final VentaPagoService ventaPagoService;

    @PostMapping("/cobros")
    public ResponseEntity<CobroPagoResponse> iniciarCobro(
            @Valid @RequestBody IniciarCobroRequest request) {
        log.debug("Solicitud de cobro simulado: medio={}, monto={}", request.getMedioPago(), request.getMonto());
        CobroPagoResponse response = pasarelaPagoService.iniciarCobro(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/cobros/{id}")
    public ResponseEntity<CobroPagoResponse> consultarEstado(@PathVariable Integer id) {
        log.debug("Consulta de estado de cobro simulado ID: {}", id);
        return ResponseEntity.ok(pasarelaPagoService.consultarEstado(id));
    }

    @PostMapping("/cobros/{id}/confirmar")
    public ResponseEntity<CobroPagoResponse> confirmarCobro(@PathVariable Integer id) {
        log.debug("Confirmación de cobro simulado ID: {}", id);
        return ResponseEntity.ok(pasarelaPagoService.confirmarCobro(id));
    }

    @PostMapping("/cobros/{id}/rechazar")
    public ResponseEntity<CobroPagoResponse> rechazarCobro(@PathVariable Integer id) {
        log.debug("Rechazo de cobro simulado ID: {}", id);
        return ResponseEntity.ok(pasarelaPagoService.rechazarCobro(id));
    }

    @PostMapping("/cobros/{id}/cancelar")
    public ResponseEntity<CobroPagoResponse> cancelarCobro(@PathVariable Integer id) {
        log.debug("Cancelación de cobro simulado ID: {}", id);
        return ResponseEntity.ok(pasarelaPagoService.cancelarCobro(id));
    }

    @GetMapping("/cobros/venta/{ventaId}")
    public ResponseEntity<List<CobroPagoResponse>> listarPorVenta(@PathVariable Integer ventaId) {
        log.debug("Listado de cobros de la venta ID: {}", ventaId);
        return ResponseEntity.ok(ventaPagoService.listarPorVenta(ventaId));
    }
}
