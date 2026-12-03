package com.example.proyecto.app.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DevolucionItemRequest {

    @NotNull(message = "El detalle de venta es obligatorio")
    private Integer detalleVentaId;

    @NotNull(message = "La cantidad es obligatoria")
    @Min(value = 1, message = "La cantidad a devolver debe ser mayor a cero")
    private Integer cantidad;

    /**
     * Estado del producto devuelto: APTO, DANADO (DAÑADO) o VENCIDO.
     * Si el lote ya está vencido por fecha, el backend lo fuerza a VENCIDO.
     */
    @NotBlank(message = "El estado del producto es obligatorio")
    private String estadoProducto;
}
