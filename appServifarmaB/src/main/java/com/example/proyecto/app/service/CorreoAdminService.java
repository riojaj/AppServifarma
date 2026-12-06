package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.response.CorreoColaResponse;
import com.example.proyecto.app.dto.response.CorreoDetalleResponse;
import com.example.proyecto.app.dto.response.CorreoPaginaResponse;
import com.example.proyecto.app.dto.response.CorreoResumenResponse;
import com.example.proyecto.app.entity.CorreoCola.EstadoCorreo;
import com.example.proyecto.app.entity.CorreoCola.TipoCorreo;

import java.time.LocalDate;

/**
 * Consultas y acciones manuales sobre la cola de correos (RF40).
 */
public interface CorreoAdminService {

    CorreoPaginaResponse listar(EstadoCorreo estado, TipoCorreo tipo, LocalDate desde,
                                LocalDate hasta, String destinatario, int pagina, int tamano);

    CorreoDetalleResponse detalle(Long id);

    CorreoColaResponse reintentar(Long id);

    CorreoColaResponse cancelar(Long id);

    CorreoResumenResponse resumen();
}
