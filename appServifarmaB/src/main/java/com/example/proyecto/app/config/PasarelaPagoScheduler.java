package com.example.proyecto.app.config;

import com.example.proyecto.app.service.PasarelaPagoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Expira periódicamente los cobros simulados que superaron su tiempo límite.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PasarelaPagoScheduler {

    private final PasarelaPagoService pasarelaPagoService;

    @Scheduled(fixedDelay = 30000)
    public void expirarCobrosPendientes() {
        try {
            int expirados = pasarelaPagoService.expirarCobrosPendientes();
            if (expirados > 0) {
                log.info("Se expiraron {} cobros simulados pendientes", expirados);
            }
        } catch (Exception e) {
            log.error("Error al expirar cobros simulados pendientes", e);
        }
    }
}
