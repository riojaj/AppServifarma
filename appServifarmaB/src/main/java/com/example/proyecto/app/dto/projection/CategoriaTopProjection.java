package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

public interface CategoriaTopProjection {

    String getCategoriaNombre();

    BigDecimal getTotalFacturado();

    Long getUnidadesVendidas();
}
