package com.example.proyecto.app.dto.request;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Confirmación de recepción de mercadería de una compra (RF31).
 * Admite recepciones parciales: por cada línea se indica cuántas
 * unidades de las pendientes llegan en esta entrega.
 */
@Data
public class RecepcionRequest {

    private List<Linea> lineas;

    @Data
    public static class Linea {
        private Integer detalleId;
        /** Unidades recibidas en esta entrega (no puede superar lo pendiente). */
        private Integer cantidadRecibida;
        /** Opcional: si la línea no traía código de lote (órdenes antiguas). */
        private String lote;
        /** Opcional: si la línea no traía fecha de vencimiento (órdenes antiguas). */
        private LocalDate fechaVencimiento;
        private BigDecimal precioVenta;

        /** RF36: ubicación de destino cuando no se detalla una distribución. */
        private Integer ubicacionId;

        /** RF36: reparto opcional de las unidades recibidas entre ubicaciones. */
        private List<UbicacionCantidad> distribucion;
    }
}
