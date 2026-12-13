package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.RecepcionRequest;
import com.example.proyecto.app.dto.request.RegistroCompraRequest;
import com.example.proyecto.app.dto.response.OrdenCompraResponse;
import com.example.proyecto.app.dto.response.UmbralVencimientoResponse;
import com.example.proyecto.app.service.OrdenCompraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * RF31: registro de compras y recepción de lotes.
 *
 * A diferencia de {@link OrdenCompraController} (que exige ADMIN a nivel de
 * clase), estas rutas solo requieren estar autenticado: cualquier usuario
 * puede registrar y recibir compras, pero la autorización de lotes con
 * vencimiento corto la valida el servicio con el rol 'admin'.
 */
@RestController
@RequestMapping("/api/compras")
@RequiredArgsConstructor
public class CompraController {

    private final OrdenCompraService ordenCompraService;

    /** Registra una compra con factura/guía y sus líneas (lote, vencimiento, cantidad, costo). */
    @PostMapping
    public ResponseEntity<OrdenCompraResponse> crearCompra(@Valid @RequestBody RegistroCompraRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ordenCompraService.crearCompra(request));
    }

    /** Lista compras; permite filtrar por estado (borrador, enviada, recibida, anulada). */
    @GetMapping
    public ResponseEntity<List<OrdenCompraResponse>> listar(@RequestParam(required = false) String estado) {
        return ResponseEntity.ok(ordenCompraService.listar(estado));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrdenCompraResponse> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(ordenCompraService.obtener(id));
    }

    /** Confirma la recepción (parcial o total) de la mercadería de una compra. */
    @PostMapping("/{id}/recepcion")
    public ResponseEntity<OrdenCompraResponse> recepcionar(@PathVariable Integer id,
                                                           @Valid @RequestBody RecepcionRequest request) {
        return ResponseEntity.ok(ordenCompraService.recepcionar(id, request));
    }

    /** Vista previa de la siguiente factura automática (el campo no es editable). */
    @GetMapping("/siguiente-factura")
    public ResponseEntity<Map<String, String>> siguienteFactura() {
        return ResponseEntity.ok(Map.of("numeroFactura", ordenCompraService.siguienteNumeroFactura()));
    }

    /** Vista previa del siguiente código de lote automático (el campo no es editable). */
    @GetMapping("/siguiente-codigo-lote")
    public ResponseEntity<Map<String, String>> siguienteCodigoLote() {
        return ResponseEntity.ok(Map.of("codigoLote", ordenCompraService.siguienteCodigoLote()));
    }

    /** Umbral de meses de vigencia (parametros_sistema) para las alertas del frontend. */
    @GetMapping("/umbral-vencimiento")
    public ResponseEntity<UmbralVencimientoResponse> umbralVencimiento() {
        return ResponseEntity.ok(ordenCompraService.obtenerUmbralVencimiento());
    }
}
