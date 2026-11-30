package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.SugerenciaReposicion;
import com.example.proyecto.app.entity.SugerenciaReposicion.EstadoSugerencia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface SugerenciaReposicionRepository
        extends JpaRepository<SugerenciaReposicion, Integer>, JpaSpecificationExecutor<SugerenciaReposicion> {

    List<SugerenciaReposicion> findByFecha(LocalDate fecha);

    Optional<SugerenciaReposicion> findByFechaAndProductoId(LocalDate fecha, Integer productoId);

    long countByFechaAndEstado(LocalDate fecha, EstadoSugerencia estado);

    long countByEstado(EstadoSugerencia estado);

    @Query("SELECT MAX(s.fecha) FROM SugerenciaReposicion s")
    Optional<LocalDate> findUltimaFecha();

    @Query("SELECT s.proveedor.id, COUNT(s) FROM SugerenciaReposicion s "
            + "WHERE s.estado = :estado AND s.proveedor IS NOT NULL GROUP BY s.proveedor.id")
    List<Object[]> contarPorProveedor(@Param("estado") EstadoSugerencia estado);
}
