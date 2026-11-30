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
 * DTO de respuesta para el reporte de rotación y permanencia de productos (RF15).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReporteRotacionPermanenciaResponse {

    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private LocalDate fechaGeneracion;
    private Integer categoriaId;
    private Integer diasSinVentasBaja;
    private BigDecimal corteRotacionAltaUnidadesDia;
    private BigDecimal corteRotacionMediaUnidadesDia;
    private int totalProductos;
    private int totalLotes;
    private List<ItemRotacion> productos;
    private List<ItemRotacion> lotes;

    private int pagina;
    private int tamanoPagina;
    private int totalPaginasProductos;
    private int totalPaginasLotes;
    private ResumenRotacion resumen;

    /**
     * Resumen agregado del reporte, calculado en base de datos (RF15).
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResumenRotacion {

        private long totalProductos;
        private long totalLotes;
        private long productosAlta;
        private long productosMedia;
        private long productosBaja;
        private long lotesAlta;
        private long lotesMedia;
        private long lotesBaja;
        private long unidadesVendidasProductos;
        private long unidadesVendidasLotes;
    }

    /**
     * Item del reporte, aplicable tanto a un producto como a un lote.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemRotacion {

        private Integer productoId;
        private String productoNombre;
        private String codigoBarras;
        private Integer loteId;
        private String lote;
        private Integer categoriaId;
        private String categoriaNombre;
        private LocalDate fechaIngreso;
        private int diasAlmacenado;
        private long unidadesVendidas;
        private BigDecimal unidadesPorDia;
        private LocalDateTime ultimaVenta;
        private Long diasSinVentas;
        private String rotacion;
    }
}
