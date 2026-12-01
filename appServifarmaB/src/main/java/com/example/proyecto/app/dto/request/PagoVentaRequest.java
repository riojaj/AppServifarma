package com.example.proyecto.app.dto.request;

import com.example.proyecto.app.entity.Venta;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Pago individual de una venta (RF35).
 * Cuando {@code cobroId} viene informado, referencia un cobro simulado ya confirmado.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PagoVentaRequest {

    @NotNull(message = "El medio de pago es obligatorio")
    private Venta.MedioPago medioPago;

    @NotNull(message = "El monto del pago es obligatorio")
    @DecimalMin(value = "0.01", message = "El monto del pago debe ser mayor a cero")
    private BigDecimal monto;

    @Size(max = 50, message = "El código de autorización no puede exceder los 50 caracteres")
    private String codigoAutorizacion;

    /**
     * Identificador de venta_pagos confirmado por la pasarela simulada.
     */
    private Integer cobroId;

    @Size(max = 100, message = "La referencia no puede exceder los 100 caracteres")
    private String referencia;
}
