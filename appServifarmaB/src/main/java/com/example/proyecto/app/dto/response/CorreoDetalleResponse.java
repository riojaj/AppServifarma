package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Detalle de un correo de la cola con su historial de intentos (RF40).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorreoDetalleResponse {

    private CorreoColaResponse correo;
    private String cuerpoHtml;
    private String cuerpoTexto;
    private boolean tieneAdjunto;
    private List<CorreoIntentoResponse> intentos;
}
