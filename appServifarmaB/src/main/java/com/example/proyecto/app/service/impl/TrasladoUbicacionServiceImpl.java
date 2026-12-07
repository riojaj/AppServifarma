package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.RedistribucionRequest;
import com.example.proyecto.app.dto.request.TransferenciaStockRequest;
import com.example.proyecto.app.dto.request.TrasladoUbicacionRequest;
import com.example.proyecto.app.dto.response.TransferenciaStockResponse;
import com.example.proyecto.app.dto.response.TrasladoUbicacionResponse;
import com.example.proyecto.app.entity.TrasladoUbicacion;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.repository.TrasladoUbicacionRepository;
import com.example.proyecto.app.service.LoteStockService;
import com.example.proyecto.app.service.TransferenciaStockService;
import com.example.proyecto.app.service.TrasladoUbicacionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TrasladoUbicacionServiceImpl implements TrasladoUbicacionService {

    private static final String MOTIVO_TRASLADO_DIRECTO = "Traslado directo de ubicaciones (RF36/RF37)";

    private final LoteStockService loteStockService;
    private final TrasladoUbicacionRepository trasladoUbicacionRepository;
    private final TransferenciaStockService transferenciaStockService;

    @Override
    @Transactional
    public TrasladoUbicacionResponse registrar(TrasladoUbicacionRequest request) {
        String motivo = request.getMotivo() == null || request.getMotivo().isBlank()
                ? MOTIVO_TRASLADO_DIRECTO : request.getMotivo().trim();
        TransferenciaStockResponse transferencia = transferenciaStockService.crearYCompletar(
                TransferenciaStockRequest.builder()
                        .loteId(request.getLoteId())
                        .ubicacionOrigenId(request.getOrigenId())
                        .ubicacionDestinoId(request.getDestinoId())
                        .cantidad(request.getCantidad())
                        .motivo(motivo)
                        .build());
        TrasladoUbicacion movimiento = trasladoUbicacionRepository
                .findFirstByTransferenciaIdOrderByFechaDesc(transferencia.getId())
                .orElseThrow(() -> new BusinessException(
                        "No se encontró el traslado generado para la transferencia "
                        + transferencia.getCodigo() + "."));
        return toResponse(movimiento);
    }

    @Override
    @Transactional
    public void redistribuir(RedistribucionRequest request) {
        loteStockService.redistribuir(request.getLoteId(), request.getDistribucion(),
                request.getMotivo());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrasladoUbicacionResponse> listar(Integer loteId, LocalDateTime desde,
                                                  LocalDateTime hasta) {
        return trasladoUbicacionRepository.buscar(loteId, desde, hasta).stream()
                .map(this::toResponse)
                .toList();
    }

    private TrasladoUbicacionResponse toResponse(TrasladoUbicacion t) {
        return TrasladoUbicacionResponse.builder()
                .id(t.getId())
                .loteId(t.getLote().getId())
                .loteNumero(t.getLote().getLote())
                .productoNombre(t.getLote().getProducto().getNombre())
                .origenId(t.getOrigen().getId())
                .origenCodigo(t.getOrigen().getCodigo())
                .origenNombre(t.getOrigen().getNombre())
                .destinoId(t.getDestino().getId())
                .destinoCodigo(t.getDestino().getCodigo())
                .destinoNombre(t.getDestino().getNombre())
                .cantidad(t.getCantidad())
                .usuarioId(t.getUsuario() == null ? null : t.getUsuario().getId())
                .usuarioNombre(t.getUsuario() == null ? null : t.getUsuario().getUsuario())
                .fecha(t.getFecha())
                .motivo(t.getMotivo())
                .transferenciaId(t.getTransferencia() == null ? null : t.getTransferencia().getId())
                .build();
    }
}
