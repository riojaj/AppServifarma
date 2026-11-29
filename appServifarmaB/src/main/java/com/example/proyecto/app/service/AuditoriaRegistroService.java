package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.response.AuditoriaPaginaResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;

import java.time.LocalDateTime;

/**
 * Servicio de la bitácora de auditoría (RF34).
 * Los registros son inmutables: solo se insertan y se consultan.
 */
public interface AuditoriaRegistroService {

    /**
     * Registra un evento usando el usuario autenticado en el contexto de seguridad.
     */
    void registrar(AuditoriaEvento.Accion accion, String modulo, String descripcion,
                   String valorAnterior, String valorNuevo, String referencia);

    /**
     * Registra un evento de autenticación con datos explícitos del usuario.
     * Se ejecuta en una transacción independiente para sobrevivir a los fallos de login.
     */
    void registrarEventoAutenticacion(Integer usuarioId, String usuarioNombre,
                                      AuditoriaEvento.Accion accion, String modulo,
                                      String descripcion, String valorAnterior, String valorNuevo);

    /**
     * Consulta paginada con filtros opcionales por usuario, acción y rango de fechas.
     */
    AuditoriaPaginaResponse consultar(Integer usuarioId, AuditoriaEvento.Accion accion,
                                      LocalDateTime inicio, LocalDateTime fin,
                                      int pagina, int tamano);

    /**
     * Años mínimos de retención configurados en parametros_sistema.
     */
    int obtenerAniosRetencion();

    /**
     * Elimina los registros que exceden el período de retención configurado.
     * @return cantidad de registros eliminados
     */
    int purgarRegistrosExpirados();
}
