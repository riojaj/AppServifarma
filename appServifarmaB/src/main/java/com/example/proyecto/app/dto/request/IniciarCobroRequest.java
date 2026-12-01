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
 * Solicitud para iniciar un cobro en la pasarela simulada.
 * Debe indicar {@code ventaId} o {@code carritoId}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IniciarCobroRequest {

    @NotNull(message = "El medio de pago es obligatorio")
    private Venta.MedioPago medioPago;

    @NotNull(message = "El monto es obligatorio")
    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
    private BigDecimal monto;

    private Integer ventaId;

    @Size(max = 100, message = "El identificador de carrito no puede exceder los 100 caracteres")
    private String carritoId;
}
