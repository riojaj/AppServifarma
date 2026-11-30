package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

public interface AgrupacionVentaProjection {

    String getEtiqueta();

    BigDecimal getTotal();

    Long getTransacciones();

    Integer getOrden();
}
