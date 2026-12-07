package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.response.PickingLineaResponse;
import com.example.proyecto.app.dto.response.PickingPlanResponse;
import com.example.proyecto.app.entity.Lote;
import com.example.proyecto.app.entity.LoteUbicacion;
import com.example.proyecto.app.entity.Producto;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.exception.StockInsuficienteException;
import com.example.proyecto.app.repository.LoteRepository;
import com.example.proyecto.app.repository.ProductoRepository;
import com.example.proyecto.app.service.LoteStockService;
import com.example.proyecto.app.service.PickingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PickingServiceImpl implements PickingService {

    private final LoteRepository loteRepository;
    private final ProductoRepository productoRepository;
    private final LoteStockService loteStockService;

    @Override
    @Transactional(readOnly = true)
    public PickingPlanResponse planificar(Integer productoId, int cantidad) {
        if (cantidad <= 0) {
            throw new ParametroInvalidoException("La cantidad debe ser mayor a cero.");
        }
        Producto producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Producto no encontrado con ID: " + productoId));
        List<Lote> candidatos = lotesFEFO(productoId);

        List<PickingLineaResponse> lineas = new ArrayList<>();
        int restante = cantidad;
        int disponible = 0;
        for (Lote lote : candidatos) {
            disponible += lote.getCantidad();
            if (restante == 0) {
                continue;
            }
            for (LoteUbicacion saldo :
                    loteStockService.ubicacionesConSaldoPorPrioridad(lote.getId())) {
                if (restante == 0) {
                    break;
                }
                int tomar = Math.min(saldo.getCantidad(), restante);
                lineas.add(toLinea(lote, saldo, tomar));
                restante -= tomar;
            }
        }

        return PickingPlanResponse.builder()
                .productoId(producto.getId())
                .productoNombre(producto.getNombre())
                .cantidadSolicitada(cantidad)
                .cantidadDisponible(disponible)
                .suficiente(disponible >= cantidad)
                .lineas(lineas)
                .build();
    }

    @Override
    @Transactional
    public List<PickingLineaResponse> descontarFEFO(Integer productoId, int cantidad, String motivo) {
        if (cantidad <= 0) {
            throw new ParametroInvalidoException("La cantidad debe ser mayor a cero.");
        }
        List<Lote> candidatos = lotesFEFO(productoId);
        List<PickingLineaResponse> lineas = new ArrayList<>();
        int restante = cantidad;

        // Bloqueo en orden ascendente de lote para prevenir interbloqueos;
        // el consumo posterior se hace en orden FEFO.
        candidatos.stream()
                .map(Lote::getId)
                .distinct()
                .sorted()
                .forEach(id -> loteRepository.findByIdForUpdate(id));

        for (Lote candidato : candidatos) {
            if (restante == 0) {
                break;
            }
            Lote lote = loteRepository.findByIdForUpdate(candidato.getId()).orElse(null);
            if (lote == null || lote.getCantidad() == null || lote.getCantidad() <= 0) {
                continue;
            }
            List<LoteUbicacion> saldos =
                    loteStockService.ubicacionesConSaldoPorPrioridad(lote.getId());
            if (saldos.isEmpty()) {
                // Lote previo a RF36 sin desglose por ubicación.
                loteStockService.asegurarSaldoInicial(lote.getId());
                saldos = loteStockService.ubicacionesConSaldoPorPrioridad(lote.getId());
            }
            for (LoteUbicacion saldo : saldos) {
                if (restante == 0) {
                    break;
                }
                if (saldo.getCantidad() <= 0) {
                    continue;
                }
                int tomar = Math.min(saldo.getCantidad(), restante);
                loteStockService.retirar(lote.getId(), saldo.getUbicacion().getId(), tomar, motivo);
                lineas.add(toLinea(lote, saldo, tomar));
                restante -= tomar;
            }
        }

        if (restante > 0) {
            throw new StockInsuficienteException(
                    "Stock insuficiente para el producto: faltan " + restante
                    + " unidad(es) para completar " + cantidad + ".");
        }
        return lineas;
    }

    private List<Lote> lotesFEFO(Integer productoId) {
        LocalDate hoy = LocalDate.now();
        return loteRepository
                .findByProductoIdAndEstadoAndCantidadGreaterThanOrderByFechaVencimientoAsc(
                        productoId, Lote.EstadoLote.activo, 0)
                .stream()
                .filter(lote -> lote.getFechaVencimiento() == null
                        || !lote.getFechaVencimiento().isBefore(hoy))
                .sorted(Comparator.comparing(Lote::getFechaVencimiento,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Lote::getId))
                .toList();
    }

    private PickingLineaResponse toLinea(Lote lote, LoteUbicacion saldo, int cantidad) {
        return PickingLineaResponse.builder()
                .productoId(lote.getProducto().getId())
                .productoNombre(lote.getProducto().getNombre())
                .loteId(lote.getId())
                .loteNumero(lote.getLote())
                .fechaVencimiento(lote.getFechaVencimiento())
                .ubicacionId(saldo.getUbicacion().getId())
                .ubicacionCodigo(saldo.getUbicacion().getCodigo())
                .ubicacionNombre(saldo.getUbicacion().getNombre())
                .ubicacionTipo(saldo.getUbicacion().getTipo())
                .cantidad(cantidad)
                .build();
    }
}
