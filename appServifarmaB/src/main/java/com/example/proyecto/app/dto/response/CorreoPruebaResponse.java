package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Resultado inmediato del envío de un correo de prueba (RF40).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorreoPruebaResponse {

    private boolean enviado;
    private String mensaje;
    private String destinatario;
    private LocalDateTime fecha;
}
