package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DevolucionDetalleResponse {

    private Integer id;
    private Integer detalleVentaId;
    private Integer productoId;
    private String productoNombre;
    private Integer loteId;
    private String lote;
    private Integer cantidad;
    private String estadoProducto;
    private BigDecimal montoDevuelto;
    private String destino;
}
