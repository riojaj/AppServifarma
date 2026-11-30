package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.HistorialCosto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HistorialCostoRepository extends JpaRepository<HistorialCosto, Integer> {

    /** Últimos costos registrados para un producto (más reciente primero). */
    List<HistorialCosto> findTop50ByProductoIdOrderByFechaDesc(Integer productoId);
}
