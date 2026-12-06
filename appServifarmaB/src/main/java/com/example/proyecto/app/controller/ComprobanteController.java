package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.ComprobanteConfiguracionRequest;
import com.example.proyecto.app.dto.request.CorregirClienteComprobanteRequest;
import com.example.proyecto.app.dto.request.ReenviarComprobanteRequest;
import com.example.proyecto.app.dto.response.ComprobanteConfiguracionResponse;
import com.example.proyecto.app.dto.response.ComprobanteEstadosResponse;
import com.example.proyecto.app.dto.response.ComprobantePaginaResponse;
import com.example.proyecto.app.dto.response.ComprobanteResponse;
import com.example.proyecto.app.dto.response.ComprobanteResumenResponse;
import com.example.proyecto.app.dto.response.ResultadoPruebaConexionComprobante;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.service.ComprobanteConfiguracionService;
import com.example.proyecto.app.service.ComprobanteService;
import com.example.proyecto.app.util.FormatoComprobantePdf;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * API de comprobantes electrónicos (RF33).
 */
@Slf4j
@RestController
@RequestMapping("/api/comprobantes")
@RequiredArgsConstructor
public class ComprobanteController {

    private final ComprobanteService comprobanteService;
    private final ComprobanteConfiguracionService configuracionService;

    @GetMapping
    public ResponseEntity<List<ComprobanteResumenResponse>> listar() {
        return ResponseEntity.ok(comprobanteService.listar());
    }

    @GetMapping("/pagina")
    public ResponseEntity<ComprobantePaginaResponse> listarPaginado(
            @RequestParam(required = false) String tipo,
            @RequestParam(required = false) String serie,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String estadoEnvio,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta,
            @RequestParam(required = false) String cliente,
            @RequestParam(required = false) String numero,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        return ResponseEntity.ok(comprobanteService.listar(tipo, serie, estado, estadoEnvio,
                desde, hasta, cliente, numero, pagina, tamano));
    }

    @GetMapping("/resumen")
    public ResponseEntity<ComprobanteEstadosResponse> resumen() {
        return ResponseEntity.ok(comprobanteService.resumen());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ComprobanteResponse> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(comprobanteService.obtener(id));
    }

    @GetMapping("/venta/{ventaId}")
    public ResponseEntity<ComprobanteResponse> obtenerPorVenta(@PathVariable Integer ventaId) {
        return ResponseEntity.ok(comprobanteService.obtenerPorVenta(ventaId));
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id,
                                      @RequestParam(defaultValue = "A4") String formato) {
        FormatoComprobantePdf formatoPdf = parsearFormato(formato);
        ComprobanteResponse comprobante = comprobanteService.obtener(id);
        byte[] contenido = comprobanteService.generarPdf(id, formatoPdf);
        String nombre = "comprobante-" + comprobante.getNumeroCompleto()
                + (formatoPdf == FormatoComprobantePdf.TICKET_80MM ? "-ticket" : "") + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
                .body(contenido);
    }

    @GetMapping("/{id}/xml")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> xml(@PathVariable Long id) {
        ComprobanteResponse comprobante = comprobanteService.obtener(id);
        String xml = comprobanteService.obtenerXml(id);
        String nombre = comprobante.getEmisorRuc() + "-" + comprobante.getTipoCodigo() + "-"
                + comprobante.getSerie() + "-" + comprobante.getCorrelativo() + ".xml";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_XML)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
                .body(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @GetMapping("/{id}/cdr")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> cdr(@PathVariable Long id) {
        ComprobanteResponse comprobante = comprobanteService.obtener(id);
        byte[] contenido = comprobanteService.obtenerCdr(id);
        String nombre = "R-" + comprobante.getEmisorRuc() + "-" + comprobante.getTipoCodigo() + "-"
                + comprobante.getSerie() + "-" + comprobante.getCorrelativo() + ".xml";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_XML)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
                .body(contenido);
    }

    @GetMapping("/configuracion")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ComprobanteConfiguracionResponse> obtenerConfiguracion() {
        return ResponseEntity.ok(configuracionService.obtenerConfiguracion());
    }

    @PutMapping("/configuracion")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ComprobanteConfiguracionResponse> actualizarConfiguracion(
            @RequestBody ComprobanteConfiguracionRequest request) {
        return ResponseEntity.ok(configuracionService.actualizarConfiguracion(request));
    }

    @PostMapping("/configuracion/prueba-conexion")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ResultadoPruebaConexionComprobante> probarConexion() {
        return ResponseEntity.ok(configuracionService.probarConexion());
    }

    @PostMapping("/{id}/reenviar")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ComprobanteResponse> reenviar(@PathVariable Long id,
                                                       @RequestBody ReenviarComprobanteRequest request) {
        return ResponseEntity.ok(comprobanteService.reenviar(id, request));
    }

    @PutMapping("/{id}/corregir-cliente")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ComprobanteResponse> corregirCliente(
            @PathVariable Long id,
            @RequestBody CorregirClienteComprobanteRequest request) {
        return ResponseEntity.ok(comprobanteService.corregirCliente(id, request));
    }

    private FormatoComprobantePdf parsearFormato(String formato) {
        try {
            return FormatoComprobantePdf.valueOf(formato.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ParametroInvalidoException(
                    "Formato de PDF no soportado: " + formato + ". Use A4 o TICKET_80MM.");
        }
    }
}
