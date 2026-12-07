package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.UbicacionRequest;
import com.example.proyecto.app.dto.response.IntegridadUbicacionResponse;
import com.example.proyecto.app.dto.response.UbicacionResponse;
import com.example.proyecto.app.entity.Ubicacion;

import java.util.List;

public interface UbicacionService {

    UbicacionResponse crear(UbicacionRequest request);

    UbicacionResponse actualizar(Integer id, UbicacionRequest request);

    UbicacionResponse obtenerPorId(Integer id);

    List<UbicacionResponse> listar(Boolean activa, Ubicacion.TipoUbicacion tipo);

    void desactivar(Integer id);

    void eliminar(Integer id);

    /**
     * Devuelve la ubicación por defecto activa de un tipo; si no existe una
     * marcada explícitamente, cae en la primera activa del tipo.
     */
    Ubicacion obtenerPorDefecto(Ubicacion.TipoUbicacion tipo);

    /**
     * Lotes cuya suma de saldos por ubicación no coincide con su stock total.
     */
    List<IntegridadUbicacionResponse> detectarInconsistencias();
}
