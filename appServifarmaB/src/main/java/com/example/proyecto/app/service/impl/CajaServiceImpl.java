package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.AperturaCajaRequest;
import com.example.proyecto.app.dto.request.CierreCajaRequest;
import com.example.proyecto.app.dto.response.CajaResponse;
import com.example.proyecto.app.dto.response.CierreCajaResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Caja;
import com.example.proyecto.app.entity.Devolucion;
import com.example.proyecto.app.entity.MovimientoCaja;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.event.CierreCajaEvent;
import com.example.proyecto.app.exception.CajaCerradaException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.mapper.CajaMapper;
import com.example.proyecto.app.repository.CajaRepository;
import com.example.proyecto.app.repository.DevolucionRepository;
import com.example.proyecto.app.repository.MovimientoCajaRepository;
import com.example.proyecto.app.repository.UsuarioRepository;
import com.example.proyecto.app.repository.VentaRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.CajaService;
import com.example.proyecto.app.service.VentaPagoService;


import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CajaServiceImpl implements CajaService {

    private static final Logger log = LoggerFactory.getLogger(CajaServiceImpl.class);

    private final CajaRepository cajaRepository;
    private final UsuarioRepository usuarioRepository;
    private final VentaRepository ventaRepository;
    private final CajaMapper cajaMapper;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final VentaPagoService ventaPagoService;
    private final DevolucionRepository devolucionRepository;
    private final MovimientoCajaRepository movimientoCajaRepository;
    private final ApplicationEventPublisher eventPublisher;

    // ==============================
    // OPERACIONES DE APERTURA Y CIERRE
    // ==============================

    @Override
    @Transactional
    public CajaResponse abrirCaja(AperturaCajaRequest request) {
        // 1. Validar que el usuario exista
        Usuario usuario = usuarioRepository.findById(request.getUsuarioAperturaId())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario con ID " + request.getUsuarioAperturaId() + " no encontrado."));

        // 2. Validar que no haya una caja abierta para el mismo usuario
        if (cajaRepository.existsByUsuarioAperturaIdAndEstado(request.getUsuarioAperturaId(), Caja.EstadoCaja.abierta)) {
            throw new CajaCerradaException("El usuario ya tiene una caja abierta. Debe cerrarla antes de abrir otra.");
        }

        // 3. Validar que no haya ninguna caja abierta en el sistema
        if (cajaRepository.findFirstByEstadoOrderByFechaAperturaDesc(Caja.EstadoCaja.abierta).isPresent()) {
            throw new CajaCerradaException("Ya existe una caja abierta en el sistema. Solo puede haber una caja abierta a la vez.");
        }

        // 4. Crear la nueva caja
        Caja caja = Caja.builder()
                .fechaApertura(LocalDateTime.now())
                .montoApertura(request.getMontoApertura())
                .usuarioApertura(usuario)
                .estado(Caja.EstadoCaja.abierta)
                .build();

        Caja saved = cajaRepository.save(caja);
        log.info("Caja abierta: ID {}, Usuario: {}, Monto inicial: {}",
                saved.getId(), usuario.getUsuario(), saved.getMontoApertura());

        try {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.APERTURA_CAJA, "CAJA",
                    "Apertura de caja por " + usuario.getUsuario(),
                    null,
                    "montoApertura=" + saved.getMontoApertura() + ", estado=abierta",
                    "CAJA:" + saved.getId());
        } catch (Exception e) {
            log.error("Error al registrar auditoría de apertura de caja: {}", e.getMessage());
        }

        return cajaMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public CierreCajaResponse cerrarCaja(CierreCajaRequest request) {
        // 1. Validar que el usuario exista
        Usuario usuario = usuarioRepository.findById(request.getUsuarioCierreId())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario con ID " + request.getUsuarioCierreId() + " no encontrado."));

        // 2. Obtener la caja abierta más reciente
        Caja caja = cajaRepository.findFirstByEstadoOrderByFechaAperturaDesc(Caja.EstadoCaja.abierta)
                .orElseThrow(() -> new CajaCerradaException("No hay una caja abierta para cerrar."));

        // 3. Calcular total de ventas neto (ventas completadas menos devoluciones aprobadas)
        BigDecimal totalVentasBrutas = ventaRepository.sumTotalByCajaIdAndEstado(
                caja.getId(), Venta.EstadoVenta.completada);
        BigDecimal totalDevuelto = devolucionRepository.sumMontoByCajaId(
                caja.getId(), Devolucion.Estado.aprobada);
        BigDecimal totalVentas = totalVentasBrutas.subtract(totalDevuelto);

        // 3.1. Separar los cobros simulados: no suman al efectivo físico esperado.
        BigDecimal totalSimulado = ventaPagoService.totalSimuladoPorCaja(caja.getId());
        // Efectivo físico esperado = ingresos en efectivo - egresos por devoluciones/anulaciones.
        BigDecimal totalEfectivoEsperado = calcularEfectivoEsperado(caja.getId())
                .subtract(calcularEgresosEfectivo(caja.getId()));

        // 4. Calcular diferencias contra el efectivo físico esperado
        BigDecimal diferencia = request.getMontoCierreDeclarado().subtract(totalEfectivoEsperado);

        // 5. Cerrar la caja
        caja.setFechaCierre(LocalDateTime.now());
        caja.setMontoCierreDeclarado(request.getMontoCierreDeclarado());
        caja.setUsuarioCierre(usuario);
        caja.setEstado(Caja.EstadoCaja.cerrada);

        Caja saved = cajaRepository.save(caja);
        log.info("Caja cerrada: ID {}, Usuario: {}, Total ventas: {}, Simulado: {}, Efectivo esperado: {}, "
                        + "Monto declarado: {}, Diferencia: {}",
                saved.getId(), usuario.getUsuario(), totalVentas, totalSimulado, totalEfectivoEsperado,
                request.getMontoCierreDeclarado(), diferencia);

        try {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.CIERRE_CAJA, "CAJA",
                    "Cierre de caja por " + usuario.getUsuario(),
                    "estado=abierta, montoApertura=" + saved.getMontoApertura(),
                    "estado=cerrada, montoDeclarado=" + request.getMontoCierreDeclarado()
                            + ", totalVentas=" + totalVentas + ", diferencia=" + diferencia,
                    "CAJA:" + saved.getId());
        } catch (Exception e) {
            log.error("Error al registrar auditoría de cierre de caja: {}", e.getMessage());
        }

        // 6. Construir respuesta
        CierreCajaResponse respuesta = CierreCajaResponse.builder()
                .cajaId(saved.getId())
                .fechaApertura(saved.getFechaApertura())
                .fechaCierre(saved.getFechaCierre())
                .montoApertura(saved.getMontoApertura())
                .totalVentas(totalVentas)
                .totalVentasSimuladas(totalSimulado)
                .totalEfectivoEsperado(totalEfectivoEsperado)
                .montoDeclarado(request.getMontoCierreDeclarado())
                .diferencia(diferencia)
                .usuarioApertura(saved.getUsuarioApertura().getNombreCompleto())
                .usuarioCierre(usuario.getNombreCompleto())
                .build();

        // 7. Publicar el cierre para que el correo se encole después del commit (RF40).
        Map<String, BigDecimal> totalesPorMedio = new LinkedHashMap<>();
        for (Venta.MedioPago medio : Venta.MedioPago.values()) {
            BigDecimal bruto = ventaRepository.sumTotalByCajaIdAndMedioPagoAndEstado(
                    saved.getId(), medio, Venta.EstadoVenta.completada);
            BigDecimal simulado = ventaPagoService.totalSimuladoPorCajaYMedio(saved.getId(), medio);
            totalesPorMedio.put(medio.name(), (bruto == null ? BigDecimal.ZERO : bruto)
                    .subtract(simulado == null ? BigDecimal.ZERO : simulado));
        }
        eventPublisher.publishEvent(CierreCajaEvent.builder()
                .cajaId(saved.getId())
                .fechaApertura(saved.getFechaApertura())
                .fechaCierre(saved.getFechaCierre())
                .usuarioApertura(saved.getUsuarioApertura().getNombreCompleto())
                .usuarioCierre(usuario.getNombreCompleto())
                .montoApertura(saved.getMontoApertura())
                .totalVentas(totalVentas)
                .totalDevoluciones(totalDevuelto)
                .totalVentasSimuladas(totalSimulado)
                .totalEfectivoEsperado(totalEfectivoEsperado)
                .montoDeclarado(request.getMontoCierreDeclarado())
                .diferencia(diferencia)
                .totalesPorMedioPago(totalesPorMedio)
                .build());

        return respuesta;
    }

    // ==============================
    // CONSULTAS DE CAJA
    // ==============================

    @Override
    public CajaResponse obtenerCajaAbierta() {
        Caja caja = cajaRepository.findFirstByEstadoOrderByFechaAperturaDesc(Caja.EstadoCaja.abierta)
                .orElseThrow(() -> new CajaCerradaException("No hay una caja abierta en el sistema."));
        return cajaMapper.toResponse(caja);
    }

    @Override
    public CajaResponse obtenerCajaPorId(Integer id) {
        Caja caja = cajaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Caja con ID " + id + " no encontrada."));
        return cajaMapper.toResponse(caja);
    }

    @Override
    public List<CajaResponse> listarTodas() {
        return cajaRepository.findAllByOrderByFechaAperturaDesc().stream()
                .map(cajaMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<CajaResponse> listarPorUsuarioApertura(Integer usuarioId) {
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new ResourceNotFoundException("Usuario con ID " + usuarioId + " no encontrado.");
        }
        return cajaRepository.findByUsuarioAperturaId(usuarioId).stream()
                .map(cajaMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<CajaResponse> listarPorFechasCierre(LocalDateTime inicio, LocalDateTime fin) {
        if (inicio == null || fin == null) {
            throw new IllegalArgumentException("Las fechas de inicio y fin son obligatorias.");
        }
        if (inicio.isAfter(fin)) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la fecha de fin.");
        }
        return cajaRepository.findByFechaCierreBetween(inicio, fin).stream()
                .map(cajaMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<CajaResponse> listarPorEstado(Caja.EstadoCaja estado) {
        return cajaRepository.findByEstado(estado).stream()
                .map(cajaMapper::toResponse)
                .collect(Collectors.toList());
    }

    // ==============================
    // VALIDACIONES Y CONSULTAS DE ESTADO
    // ==============================

    @Override
    public boolean existeCajaAbierta() {
        return cajaRepository.findFirstByEstadoOrderByFechaAperturaDesc(Caja.EstadoCaja.abierta).isPresent();
    }

    @Override
    public boolean usuarioTieneCajaAbierta(Integer usuarioId) {
        return cajaRepository.existsByUsuarioAperturaIdAndEstado(usuarioId, Caja.EstadoCaja.abierta);
    }

    @Override
    public BigDecimal obtenerTotalVentasCaja(Integer cajaId) {
        if (!cajaRepository.existsById(cajaId)) {
            throw new ResourceNotFoundException("Caja con ID " + cajaId + " no encontrada.");
        }
        BigDecimal brutas = ventaRepository.sumTotalByCajaIdAndEstado(cajaId, Venta.EstadoVenta.completada);
        BigDecimal devueltas = devolucionRepository.sumMontoByCajaId(cajaId, Devolucion.Estado.aprobada);
        return brutas.subtract(devueltas);
    }

    @Override
    public BigDecimal obtenerTotalVentasSimuladasCaja(Integer cajaId) {
        if (!cajaRepository.existsById(cajaId)) {
            throw new ResourceNotFoundException("Caja con ID " + cajaId + " no encontrada.");
        }
        return ventaPagoService.totalSimuladoPorCaja(cajaId);
    }

    @Override
    public BigDecimal obtenerTotalEfectivoEsperadoCaja(Integer cajaId) {
        if (!cajaRepository.existsById(cajaId)) {
            throw new ResourceNotFoundException("Caja con ID " + cajaId + " no encontrada.");
        }
        return calcularEfectivoEsperado(cajaId).subtract(calcularEgresosEfectivo(cajaId));
    }

    @Override
    public BigDecimal obtenerTotalVentasPorMedioPago(Integer cajaId, Venta.MedioPago medioPago) {
        if (!cajaRepository.existsById(cajaId)) {
            throw new ResourceNotFoundException("Caja con ID " + cajaId + " no encontrada.");
        }
        BigDecimal total = ventaRepository.sumTotalByCajaIdAndMedioPagoAndEstado(
                cajaId, medioPago, Venta.EstadoVenta.completada);
        BigDecimal simulado = ventaPagoService.totalSimuladoPorCajaYMedio(cajaId, medioPago);
        return total.subtract(simulado);
    }

    /**
     * Efectivo físico esperado: pagos en efectivo no simulados. Si la caja es
     * anterior a RF35 (sin filas en venta_pagos), se usa el total histórico por
     * medio de pago para no romper cierres existentes.
     */
    private BigDecimal calcularEfectivoEsperado(Integer cajaId) {
        BigDecimal porPagos = ventaPagoService.totalEfectivoNoSimuladoPorCaja(cajaId);
        if (porPagos.compareTo(BigDecimal.ZERO) > 0) {
            return porPagos;
        }
        return ventaRepository.sumTotalByCajaIdAndMedioPagoAndEstado(
                cajaId, Venta.MedioPago.efectivo, Venta.EstadoVenta.completada);
    }

    /**
     * Egresos de efectivo de la caja por devoluciones o anulaciones (RF32).
     */
    private BigDecimal calcularEgresosEfectivo(Integer cajaId) {
        return movimientoCajaRepository.sumMontoByCajaIdAndTipos(cajaId, List.of(
                MovimientoCaja.TipoMovimiento.devolucion,
                MovimientoCaja.TipoMovimiento.anulacion));
    }
}