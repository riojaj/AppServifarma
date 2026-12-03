package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.DetalleDevolucion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DetalleDevolucionRepository extends JpaRepository<DetalleDevolucion, Integer> {

    List<DetalleDevolucion> findByDevolucionId(Integer devolucionId);

    /**
     * Unidades ya devueltas de un detalle de venta (fuente de verdad del límite
     * acumulado; se consulta bajo el bloqueo pesimista de la venta).
     */
    @Query("SELECT COALESCE(SUM(dd.cantidad), 0) FROM DetalleDevolucion dd " +
           "WHERE dd.detalleVenta.id = :detalleVentaId")
    Integer sumCantidadByDetalleVentaId(@Param("detalleVentaId") Integer detalleVentaId);

    /**
     * Cantidad y monto devueltos por producto en el período (para estadísticas).
     */
    @Query("SELECT dv.lote.producto.id, COALESCE(SUM(dd.cantidad), 0), " +
           "COALESCE(SUM(dd.montoDevuelto), 0) " +
           "FROM DetalleDevolucion dd JOIN dd.detalleVenta dv JOIN dd.devolucion d " +
           "WHERE d.fecha BETWEEN :inicio AND :fin AND d.estado = :estado " +
           "GROUP BY dv.lote.producto.id")
    List<Object[]> sumCantidadAndMontoByProductoPeriodo(@Param("inicio") LocalDateTime inicio,
                                                         @Param("fin") LocalDateTime fin,
                                                         @Param("estado") com.example.proyecto.app.entity.Devolucion.Estado estado);
}
