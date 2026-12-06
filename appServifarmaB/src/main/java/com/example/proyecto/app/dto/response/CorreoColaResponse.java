package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.CorreoCola.EstadoCorreo;
import com.example.proyecto.app.entity.CorreoCola.TipoCorreo;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Resumen de un correo de la cola (sin cuerpo ni adjunto).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorreoColaResponse {

    private Long id;
    private TipoCorreo tipo;
    private String destinatario;
    private String asunto;
    private EstadoCorreo estado;
    private Integer intentos;
    private LocalDateTime proximoIntento;
    private String ultimoError;
    private String claveIdempotencia;
    private String referencia;
    private String adjuntoNombre;
    private Integer usuarioId;
    private String usuarioNombre;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaEnvio;
    private LocalDateTime fechaUltimoIntento;
}
