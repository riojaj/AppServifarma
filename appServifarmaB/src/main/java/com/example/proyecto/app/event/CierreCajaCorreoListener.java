package com.example.proyecto.app.event;

import com.example.proyecto.app.service.NotificacionCorreoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Encola el correo del cierre de caja únicamente después del commit.
 * Cualquier fallo de la notificación se registra y se aísla para no afectar
 * el cierre que ya fue confirmado en la base de datos.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CierreCajaCorreoListener {

    private final NotificacionCorreoService notificacionCorreoService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alCerrarCaja(CierreCajaEvent evento) {
        try {
            notificacionCorreoService.enviarResumenCierreCaja(evento);
        } catch (DataAccessException e) {
            log.error("No se pudo encolar el resumen del cierre de caja {}",
                    evento != null ? evento.getCajaId() : null, e);
        } catch (RuntimeException e) {
            log.error("Fallo inesperado al notificar el cierre de caja {}",
                    evento != null ? evento.getCajaId() : null, e);
        }
    }
}
