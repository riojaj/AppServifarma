package com.example.proyecto.app.repository;

import com.example.proyecto.app.dto.projection.AgrupacionVentaProjection;
import com.example.proyecto.app.dto.projection.DistribucionPagoProjection;
import com.example.proyecto.app.dto.projection.ResumenVentaProjection;
import com.example.proyecto.app.dto.projection.SerieVentaProjection;
import com.example.proyecto.app.dto.projection.ValorPeriodoProjection;
import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.entity.Venta.EstadoVenta;
import com.example.proyecto.app.entity.Venta.MedioPago;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface VentaRepository extends JpaRepository<Venta, Integer> {

    // ==============================
    // BÚSQUEDAS POR RELACIONES
    // ==============================

    List<Venta> findByUsuarioId(Integer usuarioId);
    List<Venta> findByClienteId(Integer clienteId);
    List<Venta> findByCajaId(Integer cajaId);

    // ==============================
    // FILTRADO POR ESTADO
    // ==============================

    List<Venta> findByEstado(EstadoVenta estado);
    List<Venta> findByCajaIdAndEstado(Integer cajaId, EstadoVenta estado);

    // ==============================
    // FILTRADO POR MEDIO DE PAGO
    // ==============================

    List<Venta> findByMedioPago(MedioPago medioPago);
    List<Venta> findByMedioPagoAndFechaBetween(MedioPago medioPago, LocalDateTime inicio, LocalDateTime fin);

    // ==============================
    // FILTRADO POR FECHAS (REPORTES)
    // ==============================

    List<Venta> findByFechaBetween(LocalDateTime inicio, LocalDateTime fin);
    List<Venta> findByFechaBetweenAndEstado(LocalDateTime inicio, LocalDateTime fin, EstadoVenta estado);

    // ==============================
    // CONSULTAS DE AGREGACIÓN (SUM, COUNT, AVG)
    // ==============================

    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v WHERE v.caja.id = :cajaId AND v.estado = :estado")
    BigDecimal sumTotalByCajaIdAndEstado(@Param("cajaId") Integer cajaId, @Param("estado") EstadoVenta estado);

    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = :estado")
    BigDecimal sumTotalByFechaBetweenAndEstado(@Param("inicio") LocalDateTime inicio,
                                               @Param("fin") LocalDateTime fin,
                                               @Param("estado") EstadoVenta estado);

    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v WHERE v.cliente.id = :clienteId AND v.estado = :estado")
    BigDecimal sumTotalByClienteIdAndEstado(@Param("clienteId") Integer clienteId, @Param("estado") EstadoVenta estado);

    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v WHERE v.medioPago = :medioPago AND v.fecha BETWEEN :inicio AND :fin AND v.estado = :estado")
    BigDecimal sumTotalByMedioPagoAndFechaBetween(@Param("medioPago") MedioPago medioPago,
                                                   @Param("inicio") LocalDateTime inicio,
                                                   @Param("fin") LocalDateTime fin,
                                                   @Param("estado") EstadoVenta estado);

    long countByMedioPagoAndFechaBetweenAndEstado(MedioPago medioPago, LocalDateTime inicio, LocalDateTime fin, EstadoVenta estado);

    // ==============================
    // CONSULTAS PARA REPORTES Y ESTADÍSTICAS
    // ==============================

    @Query("SELECT v FROM Venta v WHERE v.estado = :estado ORDER BY v.fecha DESC")
    List<Venta> findTopVentasRecientes(@Param("estado") EstadoVenta estado);

    @Query("SELECT v FROM Venta v JOIN FETCH v.detalles d JOIN FETCH d.lote l JOIN FETCH l.producto p WHERE v.id = :id")
    Optional<Venta> findByIdWithDetalles(@Param("id") Integer id);

    /**
     * Bloqueo pesimista de la venta para serializar devoluciones concurrentes
     * (RF32) y validar el límite acumulado dentro de la transacción.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Venta v WHERE v.id = :id")
    Optional<Venta> findByIdForUpdate(@Param("id") Integer id);

    @Query("SELECT v FROM Venta v JOIN FETCH v.detalles d JOIN FETCH d.lote l JOIN FETCH l.producto p WHERE v.cliente.id = :clienteId AND v.estado = :estado")
    List<Venta> findByClienteIdWithDetalles(@Param("clienteId") Integer clienteId, @Param("estado") EstadoVenta estado);

    @Query("SELECT DATE(v.fecha) as fecha, SUM(v.total) as total FROM Venta v " +
           "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = :estado " +
           "GROUP BY DATE(v.fecha) ORDER BY fecha ASC")
    List<Object[]> findTotalVentasAgrupadoPorDia(@Param("inicio") LocalDateTime inicio,
                                                 @Param("fin") LocalDateTime fin,
                                                 @Param("estado") EstadoVenta estado);

    @Query("SELECT YEAR(v.fecha) as anio, MONTH(v.fecha) as mes, SUM(v.total) as total FROM Venta v " +
           "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = :estado " +
           "GROUP BY YEAR(v.fecha), MONTH(v.fecha) ORDER BY anio ASC, mes ASC")
    List<Object[]> findTotalVentasAgrupadoPorMes(@Param("inicio") LocalDateTime inicio,
                                                 @Param("fin") LocalDateTime fin,
                                                 @Param("estado") EstadoVenta estado);

    // ==============================
    // MÉTODOS PARA ESTADÍSTICAS (Fase 5)
    // ==============================

    /**
     * Cuenta el número de ventas completadas en un rango de fechas.
     */
    long countByFechaBetweenAndEstado(LocalDateTime inicio, LocalDateTime fin, EstadoVenta estado);

    /**
     * Obtiene el total de ventas agrupado por medio de pago en un rango de fechas.
     * Retorna una lista de Object[] donde cada elemento es [medioPago, total, cantidadTransacciones].
     */
    @Query("SELECT v.medioPago, SUM(v.total), COUNT(v.id) FROM Venta v " +
           "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = :estado " +
           "GROUP BY v.medioPago")
    List<Object[]> findTotalVentasAgrupadoPorMedioPago(@Param("inicio") LocalDateTime inicio,
                                                       @Param("fin") LocalDateTime fin,
                                                       @Param("estado") EstadoVenta estado);

    /**
     * Obtiene el total de ventas agrupado por hora en un rango de fechas.
     * Retorna una lista de Object[] donde cada elemento es [hora, total].
     */
    @Query("SELECT FUNCTION('HOUR', v.fecha) as hora, SUM(v.total) FROM Venta v " +
           "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = :estado " +
           "GROUP BY FUNCTION('HOUR', v.fecha) ORDER BY hora ASC")
    List<Object[]> findTotalVentasAgrupadoPorHora(@Param("inicio") LocalDateTime inicio,
                                                  @Param("fin") LocalDateTime fin,
                                                  @Param("estado") EstadoVenta estado);

    // ==============================
    // MÉTODOS DE VERIFICACIÓN
    // ==============================

    boolean existsByCajaIdAndEstado(Integer cajaId, EstadoVenta estado);
    
    @Query("SELECT COALESCE(SUM(v.total), 0) FROM Venta v WHERE v.caja.id = :cajaId AND v.medioPago = :medioPago AND v.estado = :estado")
    BigDecimal sumTotalByCajaIdAndMedioPagoAndEstado(@Param("cajaId") Integer cajaId,
                                                      @Param("medioPago") MedioPago medioPago,
                                                      @Param("estado") EstadoVenta estado);

    @Query(value = "SELECT DATE(v.fecha) AS periodo, COALESCE(SUM(v.total), 0) AS total " +
            "FROM ventas v " +
            "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY DATE(v.fecha) ORDER BY periodo", nativeQuery = true)
    List<ValorPeriodoProjection> findIngresosRentabilidadPorDia(@Param("inicio") LocalDateTime inicio,
                                                                @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT DATE_FORMAT(v.fecha, '%Y-%m') AS periodo, COALESCE(SUM(v.total), 0) AS total " +
            "FROM ventas v " +
            "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY DATE_FORMAT(v.fecha, '%Y-%m') ORDER BY periodo", nativeQuery = true)
    List<ValorPeriodoProjection> findIngresosRentabilidadPorMes(@Param("inicio") LocalDateTime inicio,
                                                                 @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT COALESCE(SUM(v.total), 0) AS total, COUNT(v.id) AS transacciones " +
            "FROM ventas v WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada'", nativeQuery = true)
    ResumenVentaProjection findResumenAnalisis(@Param("inicio") LocalDateTime inicio,
                                               @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT DATE_FORMAT(v.fecha, '%Y-%m-%d') AS periodo, COALESCE(SUM(v.total), 0) AS total, " +
            "COUNT(v.id) AS transacciones, COALESCE(SUM(v.total), 0) / NULLIF(COUNT(v.id), 0) AS ticketPromedio " +
            "FROM ventas v WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY DATE_FORMAT(v.fecha, '%Y-%m-%d') ORDER BY periodo", nativeQuery = true)
    List<SerieVentaProjection> findSerieDiariaAnalisis(@Param("inicio") LocalDateTime inicio,
                                                       @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT DATE_FORMAT(v.fecha, '%Y-%m') AS periodo, COALESCE(SUM(v.total), 0) AS total, " +
            "COUNT(v.id) AS transacciones, COALESCE(SUM(v.total), 0) / NULLIF(COUNT(v.id), 0) AS ticketPromedio " +
            "FROM ventas v WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY DATE_FORMAT(v.fecha, '%Y-%m') ORDER BY periodo", nativeQuery = true)
    List<SerieVentaProjection> findSerieMensualAnalisis(@Param("inicio") LocalDateTime inicio,
                                                        @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT DATE_FORMAT(v.fecha, '%H') AS etiqueta, COALESCE(SUM(v.total), 0) AS total, " +
            "COUNT(v.id) AS transacciones, CAST(DATE_FORMAT(v.fecha, '%H') AS UNSIGNED) AS orden " +
            "FROM ventas v WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY DATE_FORMAT(v.fecha, '%H'), CAST(DATE_FORMAT(v.fecha, '%H') AS UNSIGNED) ORDER BY orden", nativeQuery = true)
    List<AgrupacionVentaProjection> findVentasPorHoraAnalisis(@Param("inicio") LocalDateTime inicio,
                                                              @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT CASE DAYOFWEEK(v.fecha) WHEN 1 THEN 'Domingo' WHEN 2 THEN 'Lunes' " +
            "WHEN 3 THEN 'Martes' WHEN 4 THEN 'Miércoles' WHEN 5 THEN 'Jueves' " +
            "WHEN 6 THEN 'Viernes' ELSE 'Sábado' END AS etiqueta, " +
            "COALESCE(SUM(v.total), 0) AS total, COUNT(v.id) AS transacciones, " +
            "CASE WHEN DAYOFWEEK(v.fecha) = 1 THEN 7 ELSE DAYOFWEEK(v.fecha) - 1 END AS orden " +
            "FROM ventas v WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY CASE DAYOFWEEK(v.fecha) WHEN 1 THEN 'Domingo' WHEN 2 THEN 'Lunes' " +
            "WHEN 3 THEN 'Martes' WHEN 4 THEN 'Miércoles' WHEN 5 THEN 'Jueves' " +
            "WHEN 6 THEN 'Viernes' ELSE 'Sábado' END, " +
            "CASE WHEN DAYOFWEEK(v.fecha) = 1 THEN 7 ELSE DAYOFWEEK(v.fecha) - 1 END ORDER BY orden", nativeQuery = true)
    List<AgrupacionVentaProjection> findVentasPorDiaSemanaAnalisis(@Param("inicio") LocalDateTime inicio,
                                                                   @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT v.medio_pago AS medioPago, COALESCE(SUM(v.total), 0) AS total, " +
            "COUNT(v.id) AS transacciones " +
            "FROM ventas v WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY v.medio_pago ORDER BY total DESC", nativeQuery = true)
    List<DistribucionPagoProjection> findDistribucionMediosPagoAnalisis(@Param("inicio") LocalDateTime inicio,
                                                                        @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT COALESCE(SUM(v.total), 0) AS total, COUNT(v.id) AS transacciones " +
            "FROM ventas v WHERE v.fecha >= :inicio AND v.fecha < :fin AND v.estado = 'completada'", nativeQuery = true)
    ResumenVentaProjection findResumenSemio(@Param("inicio") LocalDateTime inicio,
                                            @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT DATE(v.fecha) AS periodo, COALESCE(SUM(v.total), 0) AS total, " +
            "COUNT(v.id) AS transacciones " +
            "FROM ventas v WHERE v.fecha >= :inicio AND v.fecha < :fin AND v.estado = 'completada' " +
            "GROUP BY DATE(v.fecha) ORDER BY periodo", nativeQuery = true)
    List<com.example.proyecto.app.dto.projection.SerieDiariaProjection> findSerieDiariaGerencial(
            @Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT COALESCE(u.nombre_completo, u.usuario) AS etiqueta, " +
            "COALESCE(SUM(v.total), 0) AS total, COUNT(v.id) AS transacciones, 0 AS orden " +
            "FROM ventas v JOIN usuarios u ON u.id = v.usuario_id " +
            "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY u.id, COALESCE(u.nombre_completo, u.usuario) ORDER BY total DESC LIMIT 10", nativeQuery = true)
    List<AgrupacionVentaProjection> findVentasPorVendedorAnalisis(@Param("inicio") LocalDateTime inicio,
                                                                  @Param("fin") LocalDateTime fin);

}