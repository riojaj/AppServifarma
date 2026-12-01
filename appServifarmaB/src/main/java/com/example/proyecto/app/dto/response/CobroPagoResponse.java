package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.entity.VentaPago;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Representación de un cobro/pago, incluyendo los datos generados por la
 * pasarela simulada y la etiqueta SIMULADO/REAL.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CobroPagoResponse {

    private Integer id;
    private Integer ventaId;
    private String carritoId;
    private Venta.MedioPago medioPago;
    private BigDecimal monto;
    private VentaPago.EstadoPago estado;
    private Boolean esSimulado;
    private String etiqueta;

    private String codigoOperacion;
    private String qrPayload;
    private String codigoAutorizacion;
    private String marcaTarjeta;
    private String ultimos4;

    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaExpiracion;
    private LocalDateTime fechaConfirmacion;

    private String mensaje;
}
