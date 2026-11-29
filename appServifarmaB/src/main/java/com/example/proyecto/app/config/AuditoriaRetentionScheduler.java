package com.example.proyecto.app.config;

import com.example.proyecto.app.service.AuditoriaRegistroService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Purga diaria de los registros de auditoría que exceden el período de retención
 * configurado en parametros_sistema (RF34).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditoriaRetentionScheduler {

    private final AuditoriaRegistroService auditoriaRegistroService;

    @Scheduled(cron = "0 0 3 * * ?")
    public void purgarRegistrosExpirados() {
        try {
            log.info("Iniciando tarea de retención de la bitácora de auditoría");
            int eliminados = auditoriaRegistroService.purgarRegistrosExpirados();
            log.info("Tarea de retención completada: {} registros purgados", eliminados);
        } catch (Exception e) {
            log.error("Error al purgar registros de auditoría expirados", e);
        }
    }
}
