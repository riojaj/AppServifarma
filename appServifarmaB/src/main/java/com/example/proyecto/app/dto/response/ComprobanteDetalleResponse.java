package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.Producto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComprobanteDetalleResponse {

    private Long id;
    private Integer item;
    private String codigo;
    private String descripcion;
    private String unidad;
    private BigDecimal cantidad;
    private BigDecimal valorUnitario;
    private BigDecimal precioUnitario;
    private Producto.AfectacionIgv afectacionIgv;
    private BigDecimal igvLinea;
    private BigDecimal totalLinea;
}
