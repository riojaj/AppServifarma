package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.ComprobanteArchivo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ComprobanteArchivoRepository extends JpaRepository<ComprobanteArchivo, Long> {

    Optional<ComprobanteArchivo> findByComprobanteId(Long comprobanteId);
}
