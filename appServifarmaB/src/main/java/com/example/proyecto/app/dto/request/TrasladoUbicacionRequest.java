package com.example.proyecto.app.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrasladoUbicacionRequest {

    @NotNull(message = "El ID del lote es obligatorio")
    private Integer loteId;

    @NotNull(message = "La ubicación de origen es obligatoria")
    private Integer origenId;

    @NotNull(message = "La ubicación de destino es obligatoria")
    private Integer destinoId;

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor a cero")
    private Integer cantidad;

    @Size(max = 255, message = "El motivo no puede exceder los 255 caracteres")
    private String motivo;
}
