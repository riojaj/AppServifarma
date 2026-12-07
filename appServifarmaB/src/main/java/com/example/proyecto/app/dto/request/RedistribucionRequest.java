package com.example.proyecto.app.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Reasigna por completo la distribución de un lote entre ubicaciones (RF36).
 * La suma de cantidades debe coincidir con el stock total del lote.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RedistribucionRequest {

    @NotNull(message = "El ID del lote es obligatorio")
    private Integer loteId;

    @NotEmpty(message = "Debe indicar al menos una ubicación")
    @Valid
    private List<UbicacionCantidad> distribucion;

    @Size(max = 255, message = "El motivo no puede exceder los 255 caracteres")
    private String motivo;
}
