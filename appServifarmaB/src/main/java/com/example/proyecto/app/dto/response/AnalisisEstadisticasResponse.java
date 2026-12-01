package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalisisEstadisticasResponse {

    private String fechaInicio;

    private String fechaFin;

    private Long diasPeriodo;

    private String granularidad;

    private BigDecimal totalVentas;

    private Long totalTransacciones;

    private BigDecimal ticketPromedio;

    private BigDecimal totalVentasAnterior;

    private Long transaccionesAnterior;

    private BigDecimal ticketPromedioAnterior;

    private BigDecimal variacionTotalVentas;

    private BigDecimal variacionTransacciones;

    private BigDecimal variacionTicketPromedio;

    private List<SerieVenta> serieVentas;

    private List<AgrupacionVenta> ventasPorHora;

    private List<AgrupacionVenta> ventasPorDiaSemana;

    private List<ProductoVenta> topProductos;

    private List<CategoriaVenta> topCategorias;

    private List<MedioPagoVenta> distribucionMediosPago;

    /**
     * Pagos simulados, mostrados siempre por separado y etiquetados como SIMULADO.
     */
    private List<MedioPagoVenta> pagosSimulados;

    private BigDecimal totalPagosSimulados;

    private List<AgrupacionVenta> ventasPorVendedor;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SerieVenta {

        private String periodo;

        private BigDecimal total;

        private Long transacciones;

        private BigDecimal ticketPromedio;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AgrupacionVenta {

        private String etiqueta;

        private BigDecimal total;

        private Long transacciones;

        private Integer orden;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductoVenta {

        private Integer productoId;

        private String nombre;

        private Long cantidad;

        private BigDecimal totalFacturado;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CategoriaVenta {

        private String nombre;

        private BigDecimal totalFacturado;

        private Long unidades;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MedioPagoVenta {

        private String medioPago;

        private BigDecimal total;

        private Long transacciones;

        private BigDecimal porcentaje;
    }
}
