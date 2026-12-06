package com.example.proyecto.app.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Actualización de la configuración SMTP desde el panel de administración (RF40).
 * Si la contraseña llega nula o vacía se conserva la almacenada.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorreoConfiguracionRequest {

    private Boolean activo;
    private String host;
    private Integer puerto;
    private String usuario;
    private String password;
    private String seguridad;
    private String remitente;
    private String nombreRemitente;
    private Integer reintentos;
    private Integer intervaloReintentoMin;
    private Integer timeoutSegundos;
    private Integer retencionDias;
}
