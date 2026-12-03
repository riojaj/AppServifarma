package com.example.proyecto.app.repository;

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
}
