package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.CorreoConfiguracionRequest;
import com.example.proyecto.app.dto.response.CorreoConfiguracionResponse;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Gestión de la configuración SMTP almacenada en parametros_sistema (RF40).
 */
public interface SmtpConfiguracionService {

    CorreoConfiguracionResponse obtenerConfiguracion();

    CorreoConfiguracionResponse actualizarConfiguracion(CorreoConfiguracionRequest request);

    SmtpConfig obtenerConfigEfectiva();

    JavaMailSender obtenerMailSender();

    void invalidarCache();

    boolean estaActivo();

    int obtenerReintentos();

    int obtenerIntervaloReintentoMin();

    int obtenerTimeoutSegundos();

    int obtenerRetencionDias();
}
