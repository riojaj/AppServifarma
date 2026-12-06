package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.ComprobanteConfiguracionRequest;
import com.example.proyecto.app.dto.response.ComprobanteConfiguracionResponse;
import com.example.proyecto.app.dto.response.ResultadoPruebaConexionComprobante;

/**
 * Configuración del módulo de comprobantes electrónicos (RF33).
 */
public interface ComprobanteConfiguracionService {

    ComprobanteConfiguracionResponse obtenerConfiguracion();

    ComprobanteConfiguracionResponse actualizarConfiguracion(ComprobanteConfiguracionRequest request);

    ResultadoPruebaConexionComprobante probarConexion();
}
