package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

public interface ResumenDevolucionCategoriaProjection {

    BigDecimal getMonto();

    BigDecimal getCosto();

    Long getCantidad();
}
