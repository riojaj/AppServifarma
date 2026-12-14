package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.response.ConfiguracionesResponse;

import java.util.List;
import java.util.Map;

/**
 * Gestión de las configuraciones dinámicas (tabla system_configurations).
 *
 * <p>Permite leer valores efectivos y guardar únicamente las claves de la lista
 * blanca. Los valores se aplican al sistema en caliente, sin reiniciar.</p>
 */
public interface ConfigurationService {

    /**
     * Valor efectivo (BD o, si no existe, application.properties).
     */
    String getValor(String clave);

    String getValor(String clave, String valorDefecto);

    int getValorInt(String clave, int valorDefecto);

    long getValorLong(String clave, long valorDefecto);

    /**
     * Claves que el administrador puede editar desde la interfaz.
     */
    List<String> clavesEditables();

    /**
     * Vista de las configuraciones editables para el frontend (secretos enmascarados).
     */
    ConfiguracionesResponse obtenerConfiguraciones();

    /**
     * Guarda y aplica en caliente las configuraciones recibidas.
     * Rechaza cualquier clave fuera de la lista blanca.
     */
    void guardarConfiguraciones(Map<String, String> valores);
}
