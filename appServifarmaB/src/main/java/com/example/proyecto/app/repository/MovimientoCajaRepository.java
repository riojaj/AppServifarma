package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.MovimientoCaja;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;

@Repository
public interface MovimientoCajaRepository extends JpaRepository<MovimientoCaja, Integer> {

    /**
     * Total de egresos de efectivo de una caja (devoluciones y anulaciones).
     */
    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM MovimientoCaja m " +
           "WHERE m.caja.id = :cajaId AND m.tipoMovimiento IN :tipos")
    BigDecimal sumMontoByCajaIdAndTipos(@Param("cajaId") Integer cajaId,
                                        @Param("tipos") Collection<MovimientoCaja.TipoMovimiento> tipos);
}
