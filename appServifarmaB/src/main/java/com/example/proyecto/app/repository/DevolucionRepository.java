package com.example.proyecto.app.repository;

import com.example.proyecto.app.dto.projection.ResumenDevolucionCategoriaProjection;
import com.example.proyecto.app.dto.projection.ResumenDevolucionProjection;
import com.example.proyecto.app.dto.projection.ValorPeriodoProjection;
import com.example.proyecto.app.entity.Devolucion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DevolucionRepository extends JpaRepository<Devolucion, Integer>,
        JpaSpecificationExecutor<Devolucion> {

    List<Devolucion> findByVentaIdOrderByFechaDesc(Integer ventaId);

    @Query("SELECT COALESCE(SUM(d.montoDevuelto), 0) FROM Devolucion d " +
           "WHERE d.venta.id = :ventaId AND d.estado = :estado")
    BigDecimal sumMontoByVentaId(@Param("ventaId") Integer ventaId,
                                 @Param("estado") Devolucion.Estado estado);

    /**
     * Total devuelto de las ventas atendidas por una caja (para el cierre).
     */
    @Query("SELECT COALESCE(SUM(d.montoDevuelto), 0) FROM Devolucion d " +
           "WHERE d.venta.caja.id = :cajaId AND d.estado = :estado")
    BigDecimal sumMontoByCajaId(@Param("cajaId") Integer cajaId,
                                @Param("estado") Devolucion.Estado estado);

    @Query("SELECT COALESCE(SUM(d.montoDevuelto), 0) FROM Devolucion d " +
           "WHERE d.fecha BETWEEN :inicio AND :fin AND d.estado = :estado")
    BigDecimal sumMontoByPeriodo(@Param("inicio") LocalDateTime inicio,
                                 @Param("fin") LocalDateTime fin,
                                 @Param("estado") Devolucion.Estado estado);

    /**
     * Costo de compra de las unidades devueltas en el período (para descontar
     * del costo de ventas en el reporte de rentabilidad).
     */
    @Query("SELECT COALESCE(SUM(dd.cantidad * dv.precioCompraUnitario), 0) " +
            "FROM DetalleDevolucion dd JOIN dd.detalleVenta dv JOIN dd.devolucion d " +
            "WHERE d.fecha BETWEEN :inicio AND :fin AND d.estado = :estado")
    BigDecimal sumCostoByPeriodo(@Param("inicio") LocalDateTime inicio,
                                 @Param("fin") LocalDateTime fin,
                                 @Param("estado") Devolucion.Estado estado);

    @Query(value = "SELECT COALESCE(SUM(monto_devuelto), 0) AS monto, COUNT(id) AS cantidad " +
            "FROM devoluciones WHERE fecha >= :inicio AND fecha < :fin AND estado = 'aprobada'", nativeQuery = true)
    ResumenDevolucionProjection findResumenSemio(@Param("inicio") LocalDateTime inicio,
                                                 @Param("fin") LocalDateTime fin);

    @Query("SELECT COALESCE(SUM(dd.cantidad * dv.precioCompraUnitario), 0) " +
            "FROM DetalleDevolucion dd JOIN dd.detalleVenta dv JOIN dd.devolucion d " +
            "JOIN dv.lote l JOIN l.producto p " +
            "WHERE d.fecha >= :inicio AND d.fecha < :fin AND d.estado = :estado " +
            "AND (:categoriaId IS NULL OR p.categoria.id = :categoriaId)")
    BigDecimal sumCostoByPeriodoSemio(@Param("inicio") LocalDateTime inicio,
                                      @Param("fin") LocalDateTime fin,
                                      @Param("estado") Devolucion.Estado estado,
                                      @Param("categoriaId") Integer categoriaId);

    @Query(value = "SELECT COALESCE(SUM(dd.cantidad * dv.precio_unitario_venta), 0) AS monto, " +
            "COALESCE(SUM(dd.cantidad * dv.precio_compra_unitario), 0) AS costo, " +
            "COUNT(DISTINCT dd.devolucion_id) AS cantidad " +
            "FROM detalle_devoluciones dd " +
            "JOIN detalle_ventas dv ON dv.id = dd.detalle_venta_id " +
            "JOIN devoluciones d ON d.id = dd.devolucion_id " +
            "JOIN lotes l ON l.id = dv.lote_id " +
            "JOIN productos p ON p.id = l.producto_id " +
            "WHERE d.fecha >= :inicio AND d.fecha < :fin AND d.estado = 'aprobada' " +
            "AND p.categoria_id = :categoriaId", nativeQuery = true)
    ResumenDevolucionCategoriaProjection findResumenCategoriaSemio(@Param("inicio") LocalDateTime inicio,
                                                                   @Param("fin") LocalDateTime fin,
                                                                   @Param("categoriaId") Integer categoriaId);

    @Query(value = "SELECT DATE(fecha) AS periodo, COALESCE(SUM(monto_devuelto), 0) AS total " +
            "FROM devoluciones WHERE fecha >= :inicio AND fecha < :fin AND estado = 'aprobada' " +
            "GROUP BY DATE(fecha) ORDER BY periodo", nativeQuery = true)
    List<ValorPeriodoProjection> findSerieDiariaSemio(@Param("inicio") LocalDateTime inicio,
                                                      @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT DATE(d.fecha) AS periodo, " +
            "COALESCE(SUM(dd.cantidad * dv.precio_unitario_venta), 0) AS total " +
            "FROM detalle_devoluciones dd " +
            "JOIN detalle_ventas dv ON dv.id = dd.detalle_venta_id " +
            "JOIN devoluciones d ON d.id = dd.devolucion_id " +
            "JOIN lotes l ON l.id = dv.lote_id " +
            "JOIN productos p ON p.id = l.producto_id " +
            "WHERE d.fecha >= :inicio AND d.fecha < :fin AND d.estado = 'aprobada' " +
            "AND p.categoria_id = :categoriaId " +
            "GROUP BY DATE(d.fecha) ORDER BY periodo", nativeQuery = true)
    List<ValorPeriodoProjection> findSerieDiariaCategoriaSemio(@Param("inicio") LocalDateTime inicio,
                                                               @Param("fin") LocalDateTime fin,
                                                               @Param("categoriaId") Integer categoriaId);
}
