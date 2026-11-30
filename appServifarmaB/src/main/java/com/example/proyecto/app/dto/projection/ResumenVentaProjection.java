package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

public interface ResumenVentaProjection {

    BigDecimal getTotal();

    Long getTransacciones();
}
