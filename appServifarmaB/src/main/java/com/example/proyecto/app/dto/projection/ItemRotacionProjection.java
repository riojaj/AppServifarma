package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

/**
 * Proyección nativa del reporte de rotación y permanencia (RF15).
 * Los valores de fecha se devuelven como Object porque MySQL/Hibernate pueden
 * entregar java.sql.Date, java.sql.Timestamp o tipos java.time según el driver.
 */
public interface ItemRotacionProjection {

    Integer getProductoId();

    String getProductoNombre();

    String getCodigoBarras();

    Integer getLoteId();

    String getLote();

    Integer getCategoriaId();

    String getCategoriaNombre();

    Object getFechaIngreso();

    Integer getDiasAlmacenado();

    Long getUnidadesVendidas();

    BigDecimal getUnidadesPorDia();

    Object getUltimaVenta();

    Integer getDiasSinVentas();

    String getRotacion();
}
