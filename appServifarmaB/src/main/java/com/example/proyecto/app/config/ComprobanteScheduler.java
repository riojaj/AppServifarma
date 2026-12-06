package com.example.proyecto.app.config;

import com.example.proyecto.app.service.ComprobanteEnvioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Reenvío automático de comprobantes electrónicos (RF33, parte 2).
 * Se ejecuta al arrancar y luego cada 5 minutos en hora de America/Lima.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ComprobanteScheduler {

    private final ComprobanteEnvioService comprobanteEnvioService;

    @Scheduled(fixedDelay = 300000, initialDelay = 60000, zone = "America/Lima")
    public void procesarCola() {
        ejecutar("programada");
    }

    @EventListener(ApplicationReadyEvent.class)
    public void procesarAlArrancar() {
        ejecutar("al arrancar");
    }

    private void ejecutar(String origen) {
        try {
            int procesados = comprobanteEnvioService.procesarPendientes(0);
            if (procesados > 0) {
                log.info("Reenvío de comprobantes ({}): {} procesados", origen, procesados);
            }
        } catch (DataAccessException e) {
            log.error("Error de acceso a datos al procesar comprobantes ({})", origen, e);
        } catch (IllegalStateException e) {
            log.error("Error de estado al procesar comprobantes ({})", origen, e);
        }
    }
}
