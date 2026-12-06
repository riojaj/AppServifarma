package com.example.proyecto.app.service;

import com.example.proyecto.app.event.CierreCajaEvent;

/**
 * Correos automáticos de RF40 que se alimentan de otros módulos del sistema.
 */
public interface NotificacionCorreoService {

    /**
     * Encola el resumen diario de alertas para los administradores con correo.
     * No envía nada si aún no es la hora configurada, si no hay alertas
     * CRITICA/ALTA o si ya fue encolado para la fecha actual.
     *
     * @return cantidad de correos nuevos encolados
     */
    int enviarResumenAlertasDiario();

    /**
     * Encola el resumen de cierre de caja para los administradores con correo.
     * Se invoca después del commit del cierre.
     */
    void enviarResumenCierreCaja(CierreCajaEvent evento);
}
