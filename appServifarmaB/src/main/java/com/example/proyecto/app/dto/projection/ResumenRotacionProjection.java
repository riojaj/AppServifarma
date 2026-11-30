package com.example.proyecto.app.dto.projection;

/**
 * Fila agregada del resumen de rotación por producto o por lote (RF15).
 */
public interface ResumenRotacionProjection {

    String getTipo();

    String getRotacion();

    Long getCantidad();

    Long getUnidadesVendidas();
}
