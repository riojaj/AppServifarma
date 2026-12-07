package com.example.proyecto.app.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnularTransferenciaRequest {

    @NotBlank(message = "El motivo de anulación es obligatorio")
    @Size(max = 255, message = "El motivo de anulación no puede exceder los 255 caracteres")
    private String motivoAnulacion;
}
