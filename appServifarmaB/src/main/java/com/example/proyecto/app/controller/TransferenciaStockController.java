package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.AnularTransferenciaRequest;
import com.example.proyecto.app.dto.request.TransferenciaStockRequest;
import com.example.proyecto.app.dto.response.TransferenciaPendientesContadorResponse;
import com.example.proyecto.app.dto.response.TransferenciaStockPaginaResponse;
import com.example.proyecto.app.dto.response.TransferenciaStockResponse;
import com.example.proyecto.app.dto.response.TransferenciaUbicacionStockResponse;
import com.example.proyecto.app.service.TransferenciaStockService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/transferencias-stock")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
public class TransferenciaStockController {

    private final TransferenciaStockService transferenciaStockService;

    @PostMapping
    public ResponseEntity<TransferenciaStockResponse> solicitar(
            @Valid @RequestBody TransferenciaStockRequest request) {
        return new ResponseEntity<>(transferenciaStockService.solicitar(request), HttpStatus.CREATED);
    }

    @PostMapping("/crear-y-completar")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TransferenciaStockResponse> crearYCompletar(
            @Valid @RequestBody TransferenciaStockRequest request) {
        return new ResponseEntity<>(transferenciaStockService.crearYCompletar(request), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<TransferenciaStockPaginaResponse> listar(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Integer loteId,
            @RequestParam(required = false) Integer ubicacionId,
            @RequestParam(required = false) Integer usuarioSolicitaId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return ResponseEntity.ok(transferenciaStockService.listar(
                estado, loteId, ubicacionId, usuarioSolicitaId, desde, hasta, pagina, tamano));
    }

    @GetMapping("/pendientes/contador")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TransferenciaPendientesContadorResponse> contarPendientes() {
        return ResponseEntity.ok(transferenciaStockService.contarPendientes());
    }

    @GetMapping("/lotes/{loteId}/ubicaciones")
    public ResponseEntity<List<TransferenciaUbicacionStockResponse>> ubicacionesDeLote(
            @PathVariable Integer loteId) {
        return ResponseEntity.ok(transferenciaStockService.ubicacionesDeLote(loteId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransferenciaStockResponse> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(transferenciaStockService.obtener(id));
    }

    @PostMapping("/{id}/completar")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TransferenciaStockResponse> completar(@PathVariable Integer id) {
        return ResponseEntity.ok(transferenciaStockService.completar(id));
    }

    @PostMapping("/{id}/anular")
    public ResponseEntity<TransferenciaStockResponse> anular(
            @PathVariable Integer id,
            @Valid @RequestBody AnularTransferenciaRequest request) {
        return ResponseEntity.ok(transferenciaStockService.anular(id, request));
    }
}
