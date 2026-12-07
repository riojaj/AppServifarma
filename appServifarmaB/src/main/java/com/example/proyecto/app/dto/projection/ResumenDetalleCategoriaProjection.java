package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

public interface ResumenDetalleCategoriaProjection {

    BigDecimal getIngresos();

    BigDecimal getCosto();

    Long getTransacciones();
}
