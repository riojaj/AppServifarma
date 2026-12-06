package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.ComprobanteDetalle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComprobanteDetalleRepository extends JpaRepository<ComprobanteDetalle, Long> {

    List<ComprobanteDetalle> findByComprobanteIdOrderByItemAsc(Long comprobanteId);
}
