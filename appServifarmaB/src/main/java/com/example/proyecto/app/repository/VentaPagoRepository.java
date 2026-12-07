package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.entity.VentaPago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface VentaPagoRepository extends JpaRepository<VentaPago, Integer> {

    List<VentaPago> findByVentaId(Integer ventaId);

    List<VentaPago> findByVentaIdAndEsSimuladoTrue(Integer ventaId);

    boolean existsByVentaId(Integer ventaId);

    List<VentaPago> findByEstadoAndFechaExpiracionBefore(
            VentaPago.EstadoPago estado, LocalDateTime fecha);

    /**
     * Total de cobros simulados confirmados de una caja (no forma parte del efectivo fisico).
     */
    @Query("SELECT COALESCE(SUM(p.monto), 0) FROM VentaPago p " +
           "WHERE p.venta.caja.id = :cajaId AND p.venta.estado = :estadoVenta " +
           "AND p.esSimulado = true AND p.estado = :estadoPago")
    BigDecimal sumSimuladosByCaja(@Param("cajaId") Integer cajaId,
                                  @Param("estadoVenta") Venta.EstadoVenta estadoVenta,
                                  @Param("estadoPago") VentaPago.EstadoPago estadoPago);

    @Query("SELECT COALESCE(SUM(p.monto), 0) FROM VentaPago p " +
           "WHERE p.venta.caja.id = :cajaId AND p.venta.estado = :estadoVenta " +
           "AND p.medioPago = :medioPago AND p.esSimulado = true AND p.estado = :estadoPago")
    BigDecimal sumSimuladosByCajaAndMedio(@Param("cajaId") Integer cajaId,
                                          @Param("estadoVenta") Venta.EstadoVenta estadoVenta,
                                          @Param("medioPago") Venta.MedioPago medioPago,
                                          @Param("estadoPago") VentaPago.EstadoPago estadoPago);

    /**
     * Efectivo fisico esperado de una caja: pagos en efectivo no simulados y confirmados.
     */
    @Query("SELECT COALESCE(SUM(p.monto), 0) FROM VentaPago p " +
           "WHERE p.venta.caja.id = :cajaId AND p.venta.estado = :estadoVenta " +
           "AND p.medioPago = :medioPago AND p.esSimulado = false AND p.estado = :estadoPago")
    BigDecimal sumEfectivoNoSimuladoByCaja(@Param("cajaId") Integer cajaId,
                                           @Param("estadoVenta") Venta.EstadoVenta estadoVenta,
                                           @Param("medioPago") Venta.MedioPago medioPago,
                                           @Param("estadoPago") VentaPago.EstadoPago estadoPago);

    @Query("SELECT COALESCE(SUM(p.monto), 0) FROM VentaPago p " +
           "WHERE p.fechaCreacion BETWEEN :inicio AND :fin " +
           "AND p.esSimulado = true AND p.estado = :estadoPago")
    BigDecimal sumSimuladosByPeriodo(@Param("inicio") LocalDateTime inicio,
                                     @Param("fin") LocalDateTime fin,
                                     @Param("estadoPago") VentaPago.EstadoPago estadoPago);

    @Query(value = "SELECT vp.medio_pago AS medioPago, COALESCE(SUM(vp.monto), 0) AS total, " +
            "COUNT(vp.id) AS transacciones " +
            "FROM venta_pagos vp JOIN ventas v ON v.id = vp.venta_id " +
            "WHERE vp.estado = 'CONFIRMADO' AND vp.es_simulado = 0 AND v.estado = 'completada' " +
            "AND v.fecha >= :inicio AND v.fecha < :fin " +
            "AND (:categoriaId IS NULL OR EXISTS (SELECT 1 FROM detalle_ventas dv " +
            "JOIN lotes l ON l.id = dv.lote_id JOIN productos p ON p.id = l.producto_id " +
            "WHERE dv.venta_id = v.id AND p.categoria_id = :categoriaId)) " +
            "GROUP BY vp.medio_pago ORDER BY total DESC", nativeQuery = true)
    List<com.example.proyecto.app.dto.projection.DistribucionPagoProjection> distribucionRealGerencial(
            @Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin,
            @Param("categoriaId") Integer categoriaId);

    @Query("SELECT p.medioPago, COALESCE(SUM(p.monto), 0), COUNT(p.id) FROM VentaPago p " +
           "WHERE p.fechaCreacion BETWEEN :inicio AND :fin " +
           "AND p.esSimulado = true AND p.estado = :estadoPago " +
           "GROUP BY p.medioPago ORDER BY SUM(p.monto) DESC")
    List<Object[]> distribucionSimuladaPorMedioPago(@Param("inicio") LocalDateTime inicio,
                                                    @Param("fin") LocalDateTime fin,
                                                    @Param("estadoPago") VentaPago.EstadoPago estadoPago);
}
