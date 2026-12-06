package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.response.CorreoPruebaResponse;
import com.example.proyecto.app.entity.CorreoCola;
import com.example.proyecto.app.entity.CorreoCola.TipoCorreo;

/**
 * Cola persistente y envío con reintentos de notificaciones por correo (RF40).
 */
public interface EnvioCorreoService {

    CorreoCola encolar(TipoCorreo tipo, String destinatario, String asunto,
                       String cuerpoHtml, String cuerpoTexto, String claveIdempotencia,
                       String referencia, byte[] adjunto, String nombreAdjunto,
                       String tipoContenidoAdjunto);

    CorreoCola encolarSeguro(TipoCorreo tipo, String destinatario, String asunto,
                             String cuerpoHtml, String cuerpoTexto, String claveIdempotencia,
                             String referencia, byte[] adjunto, String nombreAdjunto,
                             String tipoContenidoAdjunto);

    int procesarPendientes();

    int recuperarColgados();

    int verificarYDespacharEnEsperaConexion();

    int limpiarEnviadosAntiguos();

    CorreoPruebaResponse enviarPrueba(String destinatario);
}
