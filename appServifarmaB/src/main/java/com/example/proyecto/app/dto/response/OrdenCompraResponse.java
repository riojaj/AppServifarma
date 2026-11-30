package com.example.proyecto.app.dto.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class OrdenCompraResponse {
    private Integer id;
    private String numero;
    private Integer proveedorId;
    private String proveedorNombre;
    private String proveedorEmail;
    private String proveedorTelefono;
    private Integer usuarioId;
    private LocalDateTime fechaCreacion;
    private String estado;
    /** Número de factura/guía del proveedor (RF31). */
    private String numeroFactura;
    /**
     * Estado de la recepción de mercadería, derivado de las cantidades
     * recibidas: pendiente | parcial | recibida (RF31).
     */
    private String estadoRecepcion;
    private BigDecimal total;
    private LocalDateTime fechaEnvio;
    private String canalEnvio;
    private String notas;
    private List<Detalle> detalles;

    @Data
    public static class Detalle {
        private Integer id;
        private Integer productoId;
        private String productoNombre;
        private Integer cantidad;
        private BigDecimal precio;
        private BigDecimal subtotal;
        /** Código de lote de la compra (RF31). */
        private String lote;
        private LocalDate fechaVencimiento;
        private BigDecimal precioVenta;
        private Integer cantidadRecibida;
        /** Unidades pendientes de recepción (RF31). */
        private Integer pendiente;
    }
}
