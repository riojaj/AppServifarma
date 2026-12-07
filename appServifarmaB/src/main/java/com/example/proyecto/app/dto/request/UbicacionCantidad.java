package com.example.proyecto.app.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Cantidad de unidades asignada a una ubicación concreta (RF36).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UbicacionCantidad {

    @NotNull(message = "El ID de la ubicación es obligatorio")
    private Integer ubicacionId;

    @NotNull(message = "La cantidad es obligatoria")
    @PositiveOrZero(message = "La cantidad no puede ser negativa")
    private Integer cantidad;
}
