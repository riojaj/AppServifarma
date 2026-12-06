package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Conteo de correos por estado (RF40).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorreoResumenResponse {

    private long pendiente;
    private long enviando;
    private long enviado;
    private long enEsperaConexion;
    private long fallido;
    private long cancelado;
    private long total;
}
