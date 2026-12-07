package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.UbicacionRequest;
import com.example.proyecto.app.dto.response.IntegridadUbicacionResponse;
import com.example.proyecto.app.dto.response.MensajeResponse;
import com.example.proyecto.app.dto.response.UbicacionResponse;
import com.example.proyecto.app.entity.Ubicacion;
import com.example.proyecto.app.service.UbicacionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/ubicaciones")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','VENDEDOR')")
public class UbicacionController {

    private final UbicacionService ubicacionService;

    @GetMapping
    public ResponseEntity<List<UbicacionResponse>> listar(
            @RequestParam(required = false) Boolean activa,
            @RequestParam(required = false) Ubicacion.TipoUbicacion tipo) {
        return ResponseEntity.ok(ubicacionService.listar(activa, tipo));
    }

    @GetMapping("/integridad")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<IntegridadUbicacionResponse>> integridad() {
        return ResponseEntity.ok(ubicacionService.detectarInconsistencias());
    }

    @GetMapping("/{id}")
    public ResponseEntity<UbicacionResponse> obtener(@PathVariable Integer id) {
        return ResponseEntity.ok(ubicacionService.obtenerPorId(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UbicacionResponse> crear(@Valid @RequestBody UbicacionRequest request) {
        return new ResponseEntity<>(ubicacionService.crear(request), HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UbicacionResponse> actualizar(@PathVariable Integer id,
            @Valid @RequestBody UbicacionRequest request) {
        return ResponseEntity.ok(ubicacionService.actualizar(id, request));
    }

    @PatchMapping("/{id}/desactivar")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<MensajeResponse> desactivar(@PathVariable Integer id) {
        ubicacionService.desactivar(id);
        return ResponseEntity.ok(new MensajeResponse("Ubicación desactivada correctamente"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<MensajeResponse> eliminar(@PathVariable Integer id) {
        ubicacionService.eliminar(id);
        return ResponseEntity.ok(new MensajeResponse("Ubicación eliminada correctamente"));
    }
}
