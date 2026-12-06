package com.example.proyecto.app.config;

import com.example.proyecto.app.service.EnvioCorreoService;
import com.example.proyecto.app.service.NotificacionCorreoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tareas programadas de la cola de correos (RF40).
 * La zona horaria se fija en America/Lima para respetar la hora local del negocio.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CorreoScheduler {

    private final EnvioCorreoService envioCorreoService;
    private final NotificacionCorreoService notificacionCorreoService;

    /**
     * Procesa los correos PENDIENTE con próximo intento vencido cada 30 segundos.
     */
    @Scheduled(fixedDelay = 30000, zone = "America/Lima")
    public void procesarColaCorreos() {
        try {
            int enviados = envioCorreoService.procesarPendientes();
            if (enviados > 0) {
                log.info("Cola de correos: {} correos enviados en esta ejecución", enviados);
            }
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al procesar la cola de correos", e);
        } catch (IllegalStateException e) {
            log.error("Error de configuración al procesar la cola de correos", e);
        }
    }

    /**
     * Cada 2 minutos verifica la conectividad SMTP y despacha los correos que
     * quedaron en EN_ESPERA_CONEXION, del más antiguo al más nuevo.
     */
    @Scheduled(fixedDelay = 120000, zone = "America/Lima")
    public void verificarConexionYDespachar() {
        try {
            int enviados = envioCorreoService.verificarYDespacharEnEsperaConexion();
            if (enviados > 0) {
                log.info("Cola de correos: {} correos en espera despachados al recuperar conexión",
                        enviados);
            }
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al despachar correos en espera de conexión", e);
        } catch (IllegalStateException e) {
            log.error("Error de configuración al despachar correos en espera de conexión", e);
        }
    }

    /**
     * Evalúa cada minuto si ya es la hora configurada para el resumen diario de
     * alertas. La primera ejecución ocurre al arrancar, por lo que si la
     * aplicación estaba apagada a la hora configurada, el resumen se envía al
     * iniciar. La clave de idempotencia evita duplicados el mismo día.
     */
    @Scheduled(fixedDelay = 60000, zone = "America/Lima")
    public void enviarResumenAlertasDiario() {
        try {
            int encolados = notificacionCorreoService.enviarResumenAlertasDiario();
            if (encolados > 0) {
                log.info("Resumen diario de alertas: {} correo(s) encolado(s)", encolados);
            }
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al encolar el resumen diario de alertas", e);
        } catch (IllegalStateException e) {
            log.error("Error de configuración al encolar el resumen diario de alertas", e);
        }
    }

    /**
     * Limpieza diaria de correos ENVIADO y sus adjuntos según correo_retencion_dias.
     */
    @Scheduled(cron = "0 0 4 * * ?", zone = "America/Lima")
    public void limpiarCorreosAntiguos() {
        try {
            int eliminados = envioCorreoService.limpiarEnviadosAntiguos();
            log.info("Limpieza diaria de correos completada: {} correos eliminados", eliminados);
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al limpiar correos antiguos", e);
        }
    }
}
