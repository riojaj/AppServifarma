package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.response.IndicadoresGerencialesResponse;

import java.time.LocalDate;

/**
 * Panel de indicadores gerenciales (RF38). Solo debe exponerse a roles
 * administradores; el control de acceso va en el controlador.
 */
public interface IndicadoresGerencialesService {

    /**
     * Consolida KPIs fijos (hoy y mes en curso, America/Lima), el resumen del
     * rango elegido, la serie de evolución, el top de productos, las ventas
     * por medio de pago, una foto actual de vencimientos y stock bajo, y los
     * indicadores de rotación (RF15).
     *
     * @param fechaInicio inicio del rango (inclusive); por defecto, primer día del mes actual (America/Lima)
     * @param fechaFin    fin del rango (inclusive); por defecto, hoy (America/Lima)
     * @param categoriaId categoría opcional por id; tiene prioridad sobre {@code categoria}
     * @param categoria   categoría opcional como id numérico o como nombre
     */
    IndicadoresGerencialesResponse obtenerIndicadores(LocalDate fechaInicio, LocalDate fechaFin,
                                                      Integer categoriaId, String categoria);

    /**
     * Genera el PDF del panel con los mismos datos y filtros, y registra la
     * exportación en la auditoría (RF34).
     */
    byte[] generarPdfIndicadores(LocalDate fechaInicio, LocalDate fechaFin,
                                 Integer categoriaId, String categoria);
}
