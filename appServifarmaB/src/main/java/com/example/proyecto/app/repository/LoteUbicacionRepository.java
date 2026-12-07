package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.LoteUbicacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LoteUbicacionRepository extends JpaRepository<LoteUbicacion, Integer> {

    List<LoteUbicacion> findByLoteId(Integer loteId);

    List<LoteUbicacion> findByLoteIdAndCantidadGreaterThan(Integer loteId, Integer cantidad);

    Optional<LoteUbicacion> findByLoteIdAndUbicacionId(Integer loteId, Integer ubicacionId);

    boolean existsByUbicacionId(Integer ubicacionId);

    @Query("SELECT COALESCE(SUM(lu.cantidad), 0) FROM LoteUbicacion lu WHERE lu.lote.id = :loteId")
    Integer sumCantidadByLoteId(@Param("loteId") Integer loteId);

    @Query("SELECT COALESCE(SUM(lu.cantidad), 0) FROM LoteUbicacion lu WHERE lu.ubicacion.id = :ubicacionId")
    Integer sumCantidadByUbicacionId(@Param("ubicacionId") Integer ubicacionId);

    @Query("SELECT lu FROM LoteUbicacion lu JOIN FETCH lu.ubicacion " +
            "WHERE lu.lote.id = :loteId AND lu.cantidad > 0 ORDER BY lu.ubicacion.codigo ASC")
    List<LoteUbicacion> findDistribucionPorLote(@Param("loteId") Integer loteId);

    @Query("SELECT lu FROM LoteUbicacion lu JOIN FETCH lu.lote l JOIN FETCH l.producto " +
            "JOIN FETCH lu.ubicacion " +
            "WHERE lu.ubicacion.id = :ubicacionId AND lu.cantidad > 0 " +
            "ORDER BY l.fechaVencimiento ASC, l.id ASC")
    List<LoteUbicacion> findLotesPorUbicacion(@Param("ubicacionId") Integer ubicacionId);

    /**
     * Lotes cuya suma de ubicaciones no coincide con su stock total.
     * Consulta agregada (sin recorrer en bucle) usada por el endpoint y el
     * scheduler de integridad (RF36).
     */
    @Query(value = "SELECT l.id AS loteId, l.lote AS lote, p.nombre AS productoNombre, " +
            "l.cantidad AS stockTotal, COALESCE(SUM(lu.cantidad), 0) AS sumaUbicaciones " +
            "FROM lotes l " +
            "JOIN productos p ON p.id = l.producto_id " +
            "LEFT JOIN lote_ubicaciones lu ON lu.lote_id = l.id " +
            "GROUP BY l.id, l.lote, p.nombre, l.cantidad " +
            "HAVING COALESCE(SUM(lu.cantidad), 0) <> l.cantidad " +
            "ORDER BY l.id ASC", nativeQuery = true)
    List<Object[]> findInconsistencias();
}
