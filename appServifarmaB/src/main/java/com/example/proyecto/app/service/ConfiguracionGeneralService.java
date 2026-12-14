package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.ConfiguracionGeneralRequest;
import com.example.proyecto.app.dto.response.ConfiguracionGeneralResponse;

/**
 * Configuración general de la empresa (parámetros de negocio editables).
 */
public interface ConfiguracionGeneralService {

    ConfiguracionGeneralResponse obtener();

    ConfiguracionGeneralResponse actualizar(ConfiguracionGeneralRequest request);
}
