package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

public interface SerieDiariaProjection {

    Object getPeriodo();

    BigDecimal getTotal();

    Long getTransacciones();
}
