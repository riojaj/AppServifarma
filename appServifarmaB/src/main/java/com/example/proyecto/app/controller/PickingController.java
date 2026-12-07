package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.PickingRequest;
import com.example.proyecto.app.dto.response.PickingPlanResponse;
import com.example.proyecto.app.service.PickingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/picking")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
public class PickingController {

    private final PickingService pickingService;

    /**
     * Calcula (sin descontar) desde qué lote y ubicación saldría la cantidad
     * solicitada, aplicando FEFO y la prioridad de ubicaciones.
     */
    @PostMapping("/plan")
    public ResponseEntity<PickingPlanResponse> planificar(
            @Valid @RequestBody PickingRequest request) {
        return ResponseEntity.ok(
                pickingService.planificar(request.getProductoId(), request.getCantidad()));
    }
}
