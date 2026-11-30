package com.example.proyecto.app.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoteRequest {

    @NotNull(message = "El ID del producto es obligatorio")
    private Integer productoId;

    private Integer proveedorId;

    @NotBlank(message = "El número de lote es obligatorio")
    @Size(max = 50, message = "El número de lote no puede exceder los 50 caracteres")
    private String lote;

    // ✅ NUEVO: Número de factura
    @Size(max = 50, message = "El número de factura no puede exceder los 50 caracteres")
    private String numeroFactura;

    // RF31: bandera informativa del frontend. NO autoriza nada por sí sola:
    // la autorización de vencimientos cortos es exclusiva del rol 'admin',
    // que el servidor verifica con SecurityUtils.hasRole("admin").
    private Boolean autorizarVencimientoCorto;

    @NotNull(message = "La fecha de ingreso es obligatoria")
    private LocalDate fechaIngreso;

    @NotNull(message = "La fecha de vencimiento es obligatoria")
    private LocalDate fechaVencimiento;

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor a cero")
    private Integer cantidad;

    @NotNull(message = "El precio de compra es obligatorio")
    @Positive(message = "El precio de compra debe ser mayor a cero")
    private BigDecimal precioCompra;

    @NotNull(message = "El precio de venta es obligatorio")
    @Positive(message = "El precio de venta debe ser mayor a cero")
    private BigDecimal precioVenta;
    
    private Integer usuarioId;
}