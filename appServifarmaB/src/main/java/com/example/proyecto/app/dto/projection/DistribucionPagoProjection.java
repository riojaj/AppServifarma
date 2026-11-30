package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

public interface DistribucionPagoProjection {

    String getMedioPago();

    BigDecimal getTotal();

    Long getTransacciones();
}
