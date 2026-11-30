package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

public interface ProductoMargenProjection {

    Integer getProductoId();

    String getProductoNombre();

    String getCategoriaNombre();

    BigDecimal getIngresos();

    BigDecimal getCostos();

    BigDecimal getMargen();

    Long getUnidadesVendidas();
}
