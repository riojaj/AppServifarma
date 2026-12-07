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
 * Respuesta consolidada del panel de indicadores gerenciales (RF38).
 * Las secciones de vencimientos y stock bajo son una foto al momento de
 * generar la respuesta (estado actual), no dependen del rango elegido.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IndicadoresGerencialesResponse {

    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private Integer categoriaId;
    private String categoriaNombre;
    private LocalDateTime fechaGeneracion;
    private String zonaHoraria;
    private long duracionCalculoMs;
    private boolean hayPagosSimulados;
    private boolean facturacionSimulada;

    private KpisFijos kpisFijos;
    private ResumenRango resumenRango;
    private String granularidadSerie;
    private List<PuntoSerie> serieVentas;
    private List<ProductoTop> topProductos;
    private List<MedioPagoResumen> ventasPorMedioPago;
    private ResumenPagosSimulados pagosSimulados;
    private Vencimientos vencimientos;
    private StockBajo stockBajo;
    private RotacionIndicadores rotacion;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KpisFijos {

        private BigDecimal ventasNetasHoy;
        private BigDecimal ventasNetasAyer;
        private BigDecimal variacionVentasHoyPorcentaje;
        private BigDecimal ventasNetasMesCurso;
        private BigDecimal ventasNetasMesAnteriorHastaMismaFecha;
        private BigDecimal variacionVentasMesPorcentaje;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResumenRango {

        private BigDecimal ventasNetas;
        private long cantidadTransacciones;
        private BigDecimal ticketPromedio;
        private BigDecimal costoVendido;
        private BigDecimal utilidadBruta;
        private BigDecimal margenPorcentual;
        private BigDecimal montoDevoluciones;
        private long cantidadDevoluciones;
        private BigDecimal montoMermas;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PuntoSerie {

        private String periodo;
        private LocalDate fechaInicio;
        private BigDecimal ventasNetas;
        private long cantidadTransacciones;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProductoTop {

        private Integer productoId;
        private String productoNombre;
        private long unidadesVendidas;
        private BigDecimal importe;
        private BigDecimal costoVendido;
        private BigDecimal utilidadBruta;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MedioPagoResumen {

        private String medioPago;
        private BigDecimal monto;
        private long cantidadOperaciones;
        private BigDecimal porcentaje;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResumenPagosSimulados {

        private BigDecimal total;
        private long cantidadOperaciones;
        private List<MedioPagoResumen> porMedioPago;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Vencimientos {

        private boolean esFotoActual;
        private int umbral30Dias;
        private int umbral60Dias;
        private int umbral90Dias;
        private long proximos30Dias;
        private long proximos60Dias;
        private long proximos90Dias;
        private long vencidosConStock;
        private List<VencimientoUrgente> urgentes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VencimientoUrgente {

        private Integer productoId;
        private String productoNombre;
        private Integer loteId;
        private String lote;
        private LocalDate fechaVencimiento;
        private long diasRestantes;
        private int stock;
        private boolean vencido;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StockBajo {

        private boolean esFotoActual;
        private long totalProductos;
        private List<StockCritico> criticos;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StockCritico {

        private Integer productoId;
        private String productoNombre;
        private int stock;
        private int stockMinimo;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RotacionIndicadores {

        private boolean disponible;
        private String motivo;
        private long totalProductos;
        private long productosAlta;
        private long productosMedia;
        private long productosBaja;
        private BigDecimal porcentajeProductosAlta;
        private BigDecimal porcentajeProductosMedia;
        private BigDecimal porcentajeProductosBaja;
        private long totalLotes;
        private long lotesAlta;
        private long lotesMedia;
        private long lotesBaja;
        private BigDecimal porcentajeLotesAlta;
        private BigDecimal porcentajeLotesMedia;
        private BigDecimal porcentajeLotesBaja;
        private List<ItemMasDiasSinVentas> masDiasSinVentas;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemMasDiasSinVentas {

        private Integer productoId;
        private String productoNombre;
        private Integer loteId;
        private String lote;
        private Long diasSinVentas;
        private String rotacion;
        private long unidadesVendidas;
        private LocalDateTime ultimaVenta;
    }
}
