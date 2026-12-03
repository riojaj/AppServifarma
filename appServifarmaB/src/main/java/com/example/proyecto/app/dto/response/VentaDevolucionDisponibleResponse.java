package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Vista de una venta para preparar una devolución (RF32): lo ya devuelto, lo
 * devolvible por producto y los días restantes del plazo.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VentaDevolucionDisponibleResponse {

    private Integer ventaId;
    private LocalDateTime fechaVenta;
    private BigDecimal totalVenta;
    private String estadoVenta;
    private boolean anulada;
    private Integer diasLimite;
    private Long diasRestantes;
    private BigDecimal montoDevuelto;
    private List<Item> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        private Integer detalleVentaId;
        private Integer productoId;
        private String productoNombre;
        private Integer loteId;
        private String lote;
        private LocalDate fechaVencimiento;
        private boolean loteVencido;
        private Integer cantidadVendida;
        private Integer cantidadDevuelta;
        private Integer cantidadDevolvible;
        private BigDecimal precioUnitarioVenta;
        private BigDecimal montoDevolvible;
    }
}
