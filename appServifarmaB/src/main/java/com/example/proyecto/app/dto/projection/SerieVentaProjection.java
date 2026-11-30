package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

public interface SerieVentaProjection {

    String getPeriodo();

    BigDecimal getTotal();

    Long getTransacciones();

    BigDecimal getTicketPromedio();
}
