package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.CorreoIntento.ResultadoIntento;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Intento de envío registrado en el historial (RF40).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorreoIntentoResponse {

    private Long id;
    private LocalDateTime fechaIntento;
    private ResultadoIntento resultado;
    private String causa;
}
