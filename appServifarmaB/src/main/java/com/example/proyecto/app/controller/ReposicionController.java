package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.EditarSugerenciaRequest;
import com.example.proyecto.app.dto.request.IdsSugerenciasRequest;
import com.example.proyecto.app.dto.request.ItemReposicionRequest;
import com.example.proyecto.app.dto.response.ConversionReposicionResponse;
import com.example.proyecto.app.dto.response.GeneracionReposicionResponse;
import com.example.proyecto.app.dto.response.OrdenCompraResponse;
import com.example.proyecto.app.dto.response.ReposicionPaginaResponse;
import com.example.proyecto.app.dto.response.ReposicionResumenResponse;
import com.example.proyecto.app.service.OrdenCompraService;
import com.example.proyecto.app.service.ReposicionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reposicion")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class ReposicionController {

    private final ReposicionService reposicionService;
    private final OrdenCompraService ordenCompraService;

    @GetMapping("/sugerencias")
    public ResponseEntity<ReposicionPaginaResponse> obtenerSugerencias(
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) Integer proveedorId,
            @RequestParam(required = false) String busqueda,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return ResponseEntity.ok(
                reposicionService.listar(estado, proveedorId, busqueda, pagina, tamano));
    }

    @PostMapping("/generar")
    public ResponseEntity<GeneracionReposicionResponse> generarAhora() {
        return ResponseEntity.ok(reposicionService.generarAhora());
    }

    @PutMapping("/sugerencias/{id}")
    public ResponseEntity<Void> editar(@PathVariable Integer id,
                                       @RequestBody EditarSugerenciaRequest request) {
        reposicionService.editar(id, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sugerencias/{id}/aprobar")
    public ResponseEntity<Void> aprobarUno(@PathVariable Integer id) {
        reposicionService.aprobar(List.of(id));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sugerencias/{id}/descartar")
    public ResponseEntity<Void> descartarUno(@PathVariable Integer id) {
        reposicionService.descartar(List.of(id));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/aprobar")
    public ResponseEntity<Void> aprobar(@RequestBody IdsSugerenciasRequest request) {
        reposicionService.aprobar(request.getIds());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/descartar")
    public ResponseEntity<Void> descartar(@RequestBody IdsSugerenciasRequest request) {
        reposicionService.descartar(request.getIds());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/convertir")
    public ResponseEntity<ConversionReposicionResponse> convertir(@RequestBody IdsSugerenciasRequest request) {
        return ResponseEntity.ok(reposicionService.convertir(request.getIds()));
    }

    @PostMapping("/aprobar-y-generar")
    public ResponseEntity<ConversionReposicionResponse> aprobarYGenerar(
            @RequestBody IdsSugerenciasRequest request) {
        return ResponseEntity.ok(reposicionService.aprobarYGenerar(request.getIds()));
    }

    @GetMapping("/resumen")
    public ResponseEntity<ReposicionResumenResponse> resumen() {
        return ResponseEntity.ok(reposicionService.obtenerResumen());
    }

    /** Compuerta existente con el servicio de órdenes de RF31 (una orden por proveedor). */
    @PostMapping("/convertir-orden")
    public ResponseEntity<List<OrdenCompraResponse>> convertirAOrden(
            @RequestBody List<ItemReposicionRequest> items) {
        return ResponseEntity.ok(ordenCompraService.crearDesdeReposicion(items));
    }
}
