package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.RedistribucionRequest;
import com.example.proyecto.app.dto.request.TrasladoUbicacionRequest;
import com.example.proyecto.app.dto.response.MensajeResponse;
import com.example.proyecto.app.dto.response.TrasladoUbicacionResponse;
import com.example.proyecto.app.service.TrasladoUbicacionService;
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
@RequestMapping("/api/traslados")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
public class TrasladoUbicacionController {

    private final TrasladoUbicacionService trasladoUbicacionService;

    @GetMapping
    public ResponseEntity<List<TrasladoUbicacionResponse>> listar(
            @RequestParam(required = false) Integer loteId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta) {
        return ResponseEntity.ok(trasladoUbicacionService.listar(loteId, desde, hasta));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TrasladoUbicacionResponse> registrar(
            @Valid @RequestBody TrasladoUbicacionRequest request) {
        return new ResponseEntity<>(trasladoUbicacionService.registrar(request), HttpStatus.CREATED);
    }

    @PostMapping("/redistribucion")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<MensajeResponse> redistribuir(
            @Valid @RequestBody RedistribucionRequest request) {
        trasladoUbicacionService.redistribuir(request);
        return ResponseEntity.ok(new MensajeResponse("Distribución de ubicaciones actualizada"));
    }
}
