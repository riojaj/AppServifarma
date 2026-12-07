package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.DetalleVentaUbicacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DetalleVentaUbicacionRepository extends JpaRepository<DetalleVentaUbicacion, Integer> {

    List<DetalleVentaUbicacion> findByDetalleVentaId(Integer detalleVentaId);

    @Query("SELECT dvu FROM DetalleVentaUbicacion dvu " +
            "JOIN FETCH dvu.lote JOIN FETCH dvu.ubicacion " +
            "WHERE dvu.detalleVenta.id = :detalleVentaId")
    List<DetalleVentaUbicacion> findByDetalleVentaIdConUbicacion(@Param("detalleVentaId") Integer detalleVentaId);
}
