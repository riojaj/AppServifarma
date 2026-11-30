package com.example.proyecto.app.dto.projection;

import java.math.BigDecimal;

public interface ProductoTopProjection {

    Integer getProductoId();

    String getProductoNombre();

    Long getCantidadVendida();

    BigDecimal getTotalFacturado();
}
