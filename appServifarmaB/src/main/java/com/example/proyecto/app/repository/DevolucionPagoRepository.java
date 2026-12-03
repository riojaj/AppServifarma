package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.Devolucion;
import com.example.proyecto.app.entity.DevolucionPago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DevolucionPagoRepository extends JpaRepository<DevolucionPago, Integer> {

    List<DevolucionPago> findByDevolucionId(Integer devolucionId);

    /**
     * Reintegros agrupados por medio de pago en el período (para estadísticas).
     * Retorna [medioPago, monto, cantidad].
     */
    @Query("SELECT dp.medioPago, COALESCE(SUM(dp.monto), 0), COUNT(dp.id) " +
           "FROM DevolucionPago dp JOIN dp.devolucion d " +
           "WHERE d.fecha BETWEEN :inicio AND :fin AND d.estado = :estado " +
           "GROUP BY dp.medioPago")
    List<Object[]> sumMontoByPeriodoGroupMedio(@Param("inicio") LocalDateTime inicio,
                                               @Param("fin") LocalDateTime fin,
                                               @Param("estado") Devolucion.Estado estado);
}
