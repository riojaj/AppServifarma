package com.example.proyecto.app.service;

/**
 * Configuración SMTP efectiva resuelta desde parametros_sistema, con respaldo
 * en la configuración actual de la aplicación cuando algún valor está vacío.
 * El password se mantiene en memoria solo para construir el transporte.
 */
public record SmtpConfig(
        boolean activo,
        String host,
        int puerto,
        String usuario,
        String password,
        String seguridad,
        String remitente,
        String nombreRemitente,
        int reintentos,
        int intervaloReintentoMin,
        int timeoutSegundos,
        int retencionDias) {
}
