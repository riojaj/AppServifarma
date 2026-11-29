package com.example.proyecto.app.service;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Resumen de actividad del sistema para la pestaña "Resumen" del módulo
 * de Bitácora de Auditoría. No almacena registros: solo agrega datos de
 * ventas, movimientos de stock y cajas.
 */
public interface AuditoriaResumenService {

    Map<String, Object> obtenerResumenActividad(LocalDateTime inicio, LocalDateTime fin);
}
