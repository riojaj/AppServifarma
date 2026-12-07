package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.TrasladoUbicacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TrasladoUbicacionRepository extends JpaRepository<TrasladoUbicacion, Integer>,
        JpaSpecificationExecutor<TrasladoUbicacion> {

    List<TrasladoUbicacion> findByLoteIdOrderByFechaDesc(Integer loteId);

    java.util.Optional<TrasladoUbicacion> findFirstByTransferenciaIdOrderByFechaDesc(Integer transferenciaId);

    List<TrasladoUbicacion> findByFechaBetweenOrderByFechaDesc(LocalDateTime desde, LocalDateTime hasta);

    @Query("SELECT t FROM TrasladoUbicacion t " +
            "JOIN FETCH t.lote l JOIN FETCH l.producto " +
            "JOIN FETCH t.origen JOIN FETCH t.destino " +
            "LEFT JOIN FETCH t.usuario " +
            "WHERE (:loteId IS NULL OR l.id = :loteId) " +
            "AND (:desde IS NULL OR t.fecha >= :desde) " +
            "AND (:hasta IS NULL OR t.fecha <= :hasta) " +
            "ORDER BY t.fecha DESC")
    List<TrasladoUbicacion> buscar(@Param("loteId") Integer loteId,
                                   @Param("desde") LocalDateTime desde,
                                   @Param("hasta") LocalDateTime hasta);
}
