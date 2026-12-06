package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Configuración SMTP expuesta al administrador (RF40).
 * Nunca incluye la contraseña; solo indica si está configurada.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorreoConfiguracionResponse {

    private boolean activo;
    private String host;
    private int puerto;
    private String usuario;
    private boolean passwordConfigurada;
    private String seguridad;
    private String remitente;
    private String nombreRemitente;
    private int reintentos;
    private int intervaloReintentoMin;
    private int timeoutSegundos;
    private int retencionDias;
}
