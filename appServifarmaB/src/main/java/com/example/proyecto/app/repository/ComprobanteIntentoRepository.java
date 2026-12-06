package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.ComprobanteIntento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComprobanteIntentoRepository extends JpaRepository<ComprobanteIntento, Long> {

    List<ComprobanteIntento> findByComprobanteIdOrderByNumeroIntentoDesc(Long comprobanteId);
}
