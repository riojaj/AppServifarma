package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.IniciarCobroRequest;
import com.example.proyecto.app.dto.response.CobroPagoResponse;

/**
 * Contrato de la pasarela de pagos. El POS y {@code VentaServiceImpl} dependen
 * solo de esta interfaz para que pueda reemplazarse por una pasarela real.
 */
public interface PasarelaPagoService {

    CobroPagoResponse iniciarCobro(IniciarCobroRequest request);

    CobroPagoResponse consultarEstado(Integer cobroId);

    CobroPagoResponse cancelarCobro(Integer cobroId);

    /**
     * Acción de simulación: confirma manualmente el cobro.
     */
    CobroPagoResponse confirmarCobro(Integer cobroId);

    /**
     * Acción de simulación: rechaza manualmente el cobro.
     */
    CobroPagoResponse rechazarCobro(Integer cobroId);

    boolean modoSimulacionActivo();

    /**
     * Expira los cobros pendientes que superaron su tiempo límite.
     */
    int expirarCobrosPendientes();
}
