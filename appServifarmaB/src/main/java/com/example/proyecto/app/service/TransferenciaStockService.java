package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.AnularTransferenciaRequest;
import com.example.proyecto.app.dto.request.TransferenciaStockRequest;
import com.example.proyecto.app.dto.response.TransferenciaPendientesContadorResponse;
import com.example.proyecto.app.dto.response.TransferenciaStockPaginaResponse;
import com.example.proyecto.app.dto.response.TransferenciaStockResponse;
import com.example.proyecto.app.dto.response.TransferenciaUbicacionStockResponse;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Transferencias de stock entre ubicaciones (RF37).
 * El vendedor solicita y anula las suyas; el admin ve todas, completa y anula.
 */
public interface TransferenciaStockService {

    TransferenciaStockResponse solicitar(TransferenciaStockRequest request);

    TransferenciaStockPaginaResponse listar(String estado, Integer loteId, Integer ubicacionId,
                                            Integer usuarioSolicitaId, LocalDateTime desde,
                                            LocalDateTime hasta, int pagina, int tamano);

    TransferenciaStockResponse obtener(Integer id);

    TransferenciaStockResponse completar(Integer id);

    TransferenciaStockResponse anular(Integer id, AnularTransferenciaRequest request);

    TransferenciaStockResponse crearYCompletar(TransferenciaStockRequest request);

    List<TransferenciaUbicacionStockResponse> ubicacionesDeLote(Integer loteId);

    TransferenciaPendientesContadorResponse contarPendientes();
}
