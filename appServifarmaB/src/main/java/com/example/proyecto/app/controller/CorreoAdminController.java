package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.CorreoConfiguracionRequest;
import com.example.proyecto.app.dto.request.CorreoPruebaRequest;
import com.example.proyecto.app.dto.response.CorreoColaResponse;
import com.example.proyecto.app.dto.response.CorreoConfiguracionResponse;
import com.example.proyecto.app.dto.response.CorreoDetalleResponse;
import com.example.proyecto.app.dto.response.CorreoPaginaResponse;
import com.example.proyecto.app.dto.response.CorreoPruebaResponse;
import com.example.proyecto.app.dto.response.CorreoResumenResponse;
import com.example.proyecto.app.entity.CorreoCola.EstadoCorreo;
import com.example.proyecto.app.entity.CorreoCola.TipoCorreo;
import com.example.proyecto.app.service.CorreoAdminService;
import com.example.proyecto.app.service.EnvioCorreoService;
import com.example.proyecto.app.service.SmtpConfiguracionService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * Administración de la cola de correos y de la configuración SMTP (RF40).
 * Todos los endpoints están restringidos al rol admin.
 */
@RestController
@RequestMapping("/api/correos")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class CorreoAdminController {

    private final SmtpConfiguracionService smtpConfiguracionService;
    private final EnvioCorreoService envioCorreoService;
    private final CorreoAdminService correoAdminService;

    @GetMapping("/configuracion")
    public ResponseEntity<CorreoConfiguracionResponse> obtenerConfiguracion() {
        return ResponseEntity.ok(smtpConfiguracionService.obtenerConfiguracion());
    }

    @PutMapping("/configuracion")
    public ResponseEntity<CorreoConfiguracionResponse> actualizarConfiguracion(
            @RequestBody CorreoConfiguracionRequest request) {
        return ResponseEntity.ok(smtpConfiguracionService.actualizarConfiguracion(request));
    }

    @PostMapping("/prueba")
    public ResponseEntity<CorreoPruebaResponse> enviarCorreoPrueba(
            @RequestBody(required = false) CorreoPruebaRequest request) {
        String destinatario = request != null ? request.getDestinatario() : null;
        return ResponseEntity.ok(envioCorreoService.enviarPrueba(destinatario));
    }

    @GetMapping
    public ResponseEntity<CorreoPaginaResponse> listar(
            @RequestParam(required = false) EstadoCorreo estado,
            @RequestParam(required = false) TipoCorreo tipo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String destinatario,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return ResponseEntity.ok(correoAdminService.listar(estado, tipo, desde, hasta,
                destinatario, pagina, tamano));
    }

    @GetMapping("/resumen")
    public ResponseEntity<CorreoResumenResponse> resumen() {
        return ResponseEntity.ok(correoAdminService.resumen());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CorreoDetalleResponse> detalle(@PathVariable Long id) {
        return ResponseEntity.ok(correoAdminService.detalle(id));
    }

    @PostMapping("/{id}/reintentar")
    public ResponseEntity<CorreoColaResponse> reintentar(@PathVariable Long id) {
        return ResponseEntity.ok(correoAdminService.reintentar(id));
    }

    @PostMapping("/{id}/cancelar")
    public ResponseEntity<CorreoColaResponse> cancelar(@PathVariable Long id) {
        return ResponseEntity.ok(correoAdminService.cancelar(id));
    }
}
