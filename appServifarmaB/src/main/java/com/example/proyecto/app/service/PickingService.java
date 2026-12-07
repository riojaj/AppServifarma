package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.response.PickingLineaResponse;
import com.example.proyecto.app.dto.response.PickingPlanResponse;

import java.util.List;

/**
 * Planificación y ejecución de picking por ubicación (RF36): selecciona los
 * lotes FEFO y, dentro de cada lote, las ubicaciones según la prioridad
 * configurada (vitrina/estante antes que almacén).
 */
public interface PickingService {

    /**
     * Calcula (sin modificar stock) desde qué lote y ubicación saldría una
     * cantidad de producto.
     */
    PickingPlanResponse planificar(Integer productoId, int cantidad);

    /**
     * Descuenta la cantidad solicitada siguiendo FEFO + prioridad de
     * ubicaciones y devuelve las asignaciones aplicadas (para trazabilidad en
     * {@code detalle_venta_ubicaciones}).
     */
    List<PickingLineaResponse> descontarFEFO(Integer productoId, int cantidad, String motivo);
}
