package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.response.CobroPagoResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.entity.VentaPago;
import com.example.proyecto.app.exception.DuplicadoException;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.mapper.VentaPagoMapper;
import com.example.proyecto.app.repository.VentaPagoRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.VentaPagoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class VentaPagoServiceImpl implements VentaPagoService {

    private final VentaPagoRepository ventaPagoRepository;
    private final VentaPagoMapper ventaPagoMapper;
    private final AuditoriaRegistroService auditoriaRegistroService;

    @Override
    @Transactional
    public VentaPago guardar(VentaPago pago) {
        return ventaPagoRepository.save(pago);
    }

    @Override
    public VentaPago obtenerEntidad(Integer id) {
        return ventaPagoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cobro/pago con ID " + id + " no encontrado."));
    }

    @Override
    public CobroPagoResponse obtener(Integer id) {
        return ventaPagoMapper.toResponse(obtenerEntidad(id));
    }

    @Override
    public List<CobroPagoResponse> listarPorVenta(Integer ventaId) {
        return ventaPagoRepository.findByVentaId(ventaId).stream()
                .map(ventaPagoMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<VentaPago> listarEntidadesPorVenta(Integer ventaId) {
        return ventaPagoRepository.findByVentaId(ventaId);
    }

    @Override
    public List<CobroPagoResponse> listarSimuladosPorVenta(Integer ventaId) {
        return ventaPagoRepository.findByVentaIdAndEsSimuladoTrue(ventaId).stream()
                .map(ventaPagoMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void vincularCobroAVenta(Integer pagoId, Venta venta) {
        VentaPago pago = obtenerEntidad(pagoId);

        if (pago.getEstado() != VentaPago.EstadoPago.CONFIRMADO) {
            throw new ParametroInvalidoException(
                    "El cobro " + pagoId + " no está CONFIRMADO y no puede usarse en una venta.");
        }

        if (pago.getVenta() != null) {
            if (venta != null && pago.getVenta().getId().equals(venta.getId())) {
                return;
            }
            throw new DuplicadoException(
                    "El cobro " + pagoId + " ya fue utilizado en otra venta (idempotencia).");
        }

        pago.setVenta(venta);
        ventaPagoRepository.save(pago);
        log.info("Cobro {} vinculado a la venta {}", pagoId, venta != null ? venta.getId() : null);
    }

    @Override
    public BigDecimal totalSimuladoPorCaja(Integer cajaId) {
        return ventaPagoRepository.sumSimuladosByCaja(cajaId,
                Venta.EstadoVenta.completada, VentaPago.EstadoPago.CONFIRMADO);
    }

    @Override
    public BigDecimal totalSimuladoPorCajaYMedio(Integer cajaId, Venta.MedioPago medioPago) {
        return ventaPagoRepository.sumSimuladosByCajaAndMedio(cajaId,
                Venta.EstadoVenta.completada, medioPago, VentaPago.EstadoPago.CONFIRMADO);
    }

    @Override
    public BigDecimal totalEfectivoNoSimuladoPorCaja(Integer cajaId) {
        return ventaPagoRepository.sumEfectivoNoSimuladoByCaja(cajaId,
                Venta.EstadoVenta.completada, Venta.MedioPago.efectivo, VentaPago.EstadoPago.CONFIRMADO);
    }

    @Override
    public BigDecimal totalSimuladoPorPeriodo(LocalDateTime inicio, LocalDateTime fin) {
        return ventaPagoRepository.sumSimuladosByPeriodo(inicio, fin, VentaPago.EstadoPago.CONFIRMADO);
    }

    @Override
    public List<Object[]> distribucionSimuladaPorMedioPago(LocalDateTime inicio, LocalDateTime fin) {
        return ventaPagoRepository.distribucionSimuladaPorMedioPago(
                inicio, fin, VentaPago.EstadoPago.CONFIRMADO);
    }

    @Override
    @Transactional
    public int expirarCobrosPendientes() {
        List<VentaPago> pendientes = ventaPagoRepository
                .findByEstadoAndFechaExpiracionBefore(VentaPago.EstadoPago.PENDIENTE, LocalDateTime.now());
        if (pendientes.isEmpty()) {
            return 0;
        }
        pendientes.forEach(p -> p.setEstado(VentaPago.EstadoPago.EXPIRADO));
        ventaPagoRepository.saveAll(pendientes);

        for (VentaPago pago : pendientes) {
            if (Boolean.TRUE.equals(pago.getEsSimulado())) {
                try {
                    auditoriaRegistroService.registrar(
                            AuditoriaEvento.Accion.COBRO_SIMULADO_EXPIRADO, "PAGOS",
                            "SIMULADO - Cobro expirado automáticamente (cobro " + pago.getId() + ")",
                            null,
                            "estado=EXPIRADO, medio=" + pago.getMedioPago()
                                    + ", monto=" + pago.getMonto(),
                            "VENTA_PAGO:" + pago.getId());
                } catch (Exception e) {
                    log.error("Error al auditar expiración del cobro {}: {}", pago.getId(), e.getMessage());
                }
            }
        }

        log.info("Se marcaron {} cobros pendientes como EXPIRADO", pendientes.size());
        return pendientes.size();
    }
}
