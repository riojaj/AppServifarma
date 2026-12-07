package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.RedistribucionRequest;
import com.example.proyecto.app.dto.request.TrasladoUbicacionRequest;
import com.example.proyecto.app.dto.response.TrasladoUbicacionResponse;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Traslados de stock entre ubicaciones y consulta de su historial (RF36).
 */
public interface TrasladoUbicacionService {

    TrasladoUbicacionResponse registrar(TrasladoUbicacionRequest request);

    void redistribuir(RedistribucionRequest request);

    List<TrasladoUbicacionResponse> listar(Integer loteId, LocalDateTime desde, LocalDateTime hasta);
}
