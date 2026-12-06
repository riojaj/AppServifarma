package com.example.proyecto.app.service;

/**
 * Envío de comprobantes al proveedor (RF33).
 *
 * <p>Debe invocarse fuera del hilo de la petición de venta (por ejemplo desde un
 * scheduler en la parte 2). No se expone directamente al POS.</p>
 */
public interface ComprobanteEnvioService {

    /** Envía o reintenta un comprobante concreto. */
    void enviar(Long comprobanteId);

    /**
     * Procesa hasta {@code limite} comprobantes pendientes cuyo próximo intento
     * ya venció.
     *
     * @return cantidad de comprobantes procesados
     */
    int procesarPendientes(int limite);
}
