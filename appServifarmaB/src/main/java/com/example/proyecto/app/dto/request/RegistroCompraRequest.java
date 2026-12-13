package com.example.proyecto.app.dto.request;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Registro de una compra a proveedor con recepción de lotes (RF31).
 * Incluye número de factura/guía y, por cada producto, el código de lote,
 * la fecha de vencimiento, la cantidad y el costo unitario.
 */
@Data
public class RegistroCompraRequest {

    private Integer proveedorId;

    /**
     * Número de factura o guía de remisión (opcional, pero único por proveedor si viene).
     * Si viene vacío, el sistema genera automáticamente uno con formato F001-########.
     */
    private String numeroFactura;

    private String notas;

    private List<Linea> lineas;

    @Data
    public static class Linea {
        private Integer productoId;
        /** Unidades compradas (pueden recibirse en varias entregas). */
        private Integer cantidad;
        /**
         * Código del lote que ingresa. En Gestión de Compras es automático y no
         * editable (estándar LOTE-año-secuencia); si viene vacío se genera al guardar.
         */
        private String lote;
        private LocalDate fechaVencimiento;
        private BigDecimal costoUnitario;
        private BigDecimal precioVenta;
    }
}
