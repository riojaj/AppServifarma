package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.CorregirClienteComprobanteRequest;
import com.example.proyecto.app.dto.request.ReenviarComprobanteRequest;
import com.example.proyecto.app.dto.response.ComprobanteEstadosResponse;
import com.example.proyecto.app.dto.response.ComprobantePaginaResponse;
import com.example.proyecto.app.dto.response.ComprobanteResponse;
import com.example.proyecto.app.dto.response.ComprobanteResumenResponse;
import com.example.proyecto.app.util.FormatoComprobantePdf;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Consultas, descargas y acciones administrativas de comprobantes (RF33).
 */
public interface ComprobanteService {

    ComprobanteResponse obtener(Long id);

    List<ComprobanteResumenResponse> listar();

    ComprobantePaginaResponse listar(String tipo, String serie, String estado, String estadoEnvio,
                                     LocalDateTime desde, LocalDateTime hasta, String cliente,
                                     String numero, int pagina, int tamano);

    ComprobanteEstadosResponse resumen();

    ComprobanteResponse obtenerPorVenta(Integer ventaId);

    byte[] generarPdf(Long id, FormatoComprobantePdf formato);

    String obtenerXml(Long id);

    byte[] obtenerCdr(Long id);

    ComprobanteResponse reenviar(Long id, ReenviarComprobanteRequest request);

    ComprobanteResponse corregirCliente(Long id, CorregirClienteComprobanteRequest request);
}
