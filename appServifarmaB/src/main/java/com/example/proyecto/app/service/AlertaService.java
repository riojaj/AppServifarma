package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.response.AlertasPaginaResponse;
import com.example.proyecto.app.dto.response.AlertasResumenResponse;

import java.util.List;

/**
 * Centro unificado de alertas del sistema (RF06, absorbe RF30).
 */
public interface AlertaService {

    /**
     * Detecta STOCK_BAJO y CAJA_ABIERTA_MAS_DE_24H usando consultas agregadas.
     */
    void detectarAlertasOperativas();

    /**
     * Detecta PROXIMO_VENCIMIENTO, LOTE_VENCIDO y SUGERENCIA_REPOSICION.
     */
    void detectarAlertasInventario();

    /**
     * Detecta comprobantes electrónicos rechazados, con error de configuración
     * o pendientes más tiempo del permitido (RF06 + RF33).
     */
    void detectarAlertasComprobantes();

    /**
     * Detecta lotes cuyo stock total no coincide con la suma de sus saldos por
     * ubicación (RF36).
     */
    void detectarAlertasIntegridadUbicacion();

    /**
     * Detecta transferencias de stock pendientes de resolver (RF37): crea una
     * alerta por solicitud y la escala a ALTA si supera el plazo configurado.
     */
    void detectarAlertasTransferenciasPendientes();

    AlertasPaginaResponse listar(String severidad, String estado, String tipo, String busqueda,
                                 int pagina, int tamano);

    AlertasResumenResponse resumen(int limite);

    void marcarLeida(Integer id);

    void marcarLeidas(List<Integer> ids);

    void marcarTodasLeidas();

    void resolver(Integer id);

    void resolver(List<Integer> ids);
}
