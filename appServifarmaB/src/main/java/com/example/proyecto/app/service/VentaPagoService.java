package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.response.CobroPagoResponse;
import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.entity.VentaPago;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Servicio de persistencia y consultas de {@code venta_pagos} (RF35).
 */
public interface VentaPagoService {

    VentaPago guardar(VentaPago pago);

    VentaPago obtenerEntidad(Integer id);

    CobroPagoResponse obtener(Integer id);

    List<CobroPagoResponse> listarPorVenta(Integer ventaId);

    /**
     * Entidades de pago de una venta (RF33: desglose de pagos del comprobante).
     */
    List<VentaPago> listarEntidadesPorVenta(Integer ventaId);

    List<CobroPagoResponse> listarSimuladosPorVenta(Integer ventaId);

    /**
     * Vincula un cobro confirmado a una venta. Un cobro confirmado no puede
     * ser reutilizado por otra venta ni modificarse después.
     */
    void vincularCobroAVenta(Integer pagoId, Venta venta);

    BigDecimal totalSimuladoPorCaja(Integer cajaId);

    BigDecimal totalSimuladoPorCajaYMedio(Integer cajaId, Venta.MedioPago medioPago);

    BigDecimal totalEfectivoNoSimuladoPorCaja(Integer cajaId);

    BigDecimal totalSimuladoPorPeriodo(LocalDateTime inicio, LocalDateTime fin);

    List<Object[]> distribucionSimuladaPorMedioPago(LocalDateTime inicio, LocalDateTime fin);

    /**
     * Marca como EXPIRADO todo cobro pendiente cuya fecha de expiración ya pasó.
     *
     * @return cantidad de cobros expirados
     */
    int expirarCobrosPendientes();
}
