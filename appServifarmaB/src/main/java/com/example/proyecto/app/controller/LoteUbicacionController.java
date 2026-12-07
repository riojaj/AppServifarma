package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.response.LoteUbicacionResponse;
import com.example.proyecto.app.service.LoteStockService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/lotes/{loteId}/ubicaciones")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
public class LoteUbicacionController {

    private final LoteStockService loteStockService;

    @GetMapping
    public ResponseEntity<List<LoteUbicacionResponse>> distribucion(@PathVariable Integer loteId) {
        return ResponseEntity.ok(loteStockService.obtenerDistribucion(loteId));
    }
}
