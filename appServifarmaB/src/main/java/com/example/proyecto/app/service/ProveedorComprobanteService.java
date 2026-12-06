package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.response.ResultadoConsultaComprobante;
import com.example.proyecto.app.dto.response.ResultadoEnvioComprobante;
import com.example.proyecto.app.dto.response.ResultadoPruebaConexionComprobante;

import java.io.IOException;

/**
 * Contrato de un proveedor de comprobantes electrónicos (RF33).
 *
 * <p>La primera versión incluye únicamente una implementación SIMULADA. Un
 * proveedor real (OSE/PSE/SUNAT) debe implementar esta interfaz para reemplazar
 * la simulación sin tocar la lógica de emisión.</p>
 */
public interface ProveedorComprobanteService {

    /** Nombre corto que identifica al proveedor en parametros_sistema. */
    String getNombre();

    /**
     * Envía el XML (firmado o no) y devuelve el resultado del intento.
     * Los timeouts se reciben desde parametros_sistema para que un proveedor
     * real los aplique a sus conexiones HTTP.
     */
    ResultadoEnvioComprobante enviar(String xml, String nombreArchivo,
                                     int timeoutConexionSegundos, int timeoutLecturaSegundos)
            throws IOException, InterruptedException;

    /** Consulta el estado actual del comprobante en el proveedor. */
    ResultadoConsultaComprobante consultar(String nombreArchivo);

    /** Prueba de conectividad/configuración desde la pantalla de administración. */
    ResultadoPruebaConexionComprobante probarConexion();

    /**
     * Reservado para una etapa posterior (resumen diario de boletas).
     * TODO RF33: implementar el XML de resumen diario y su envío real.
     */
    default void enviarResumenDiario(String xml) {
        throw new UnsupportedOperationException(
                "El envío real del resumen diario aún no está implementado (RF33).");
    }

    /**
     * Reservado para una etapa posterior (comunicación de baja).
     * TODO RF33: implementar el XML de baja y su envío real.
     */
    default void comunicarBaja(String xml) {
        throw new UnsupportedOperationException(
                "La comunicación real de baja aún no está implementada (RF33).");
    }
}
