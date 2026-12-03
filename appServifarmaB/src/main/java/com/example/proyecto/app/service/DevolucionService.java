package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.DevolucionRequest;
import com.example.proyecto.app.dto.response.DevolucionPaginaResponse;
import com.example.proyecto.app.dto.response.DevolucionResponse;
import com.example.proyecto.app.dto.response.VentaDevolucionDisponibleResponse;

import java.time.LocalDateTime;

/**
 * Gestión de devoluciones y anulación de ventas (RF32).
 */
public interface DevolucionService {

    /**
     * Consulta una venta para preparar una devolución: lo ya devuelto, lo
     * devolvible por producto y los días restantes del plazo.
     */
    VentaDevolucionDisponibleResponse consultarVentaParaDevolucion(Integer ventaId);

    /**
     * Registra una devolución total o parcial con autorización de un admin.
     * Todo ocurre en una única transacción.
     */
    DevolucionResponse registrarDevolucion(DevolucionRequest request);

    /**
     * Listado paginado con filtros opcionales por fechas, estado, producto y
     * usuario (solicitante o autorizador).
     */
    DevolucionPaginaResponse listarDevoluciones(LocalDateTime inicio, LocalDateTime fin,
                                                String estado, Integer productoId, Integer usuarioId,
                                                int pagina, int tamano);

    /**
     * Detalle completo de una devolución.
     */
    DevolucionResponse obtenerDevolucionPorId(Integer id);
}
