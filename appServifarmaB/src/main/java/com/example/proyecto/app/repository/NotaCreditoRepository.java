package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.NotaCredito;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotaCreditoRepository extends JpaRepository<NotaCredito, Integer> {

    Optional<NotaCredito> findByDevolucionId(Integer devolucionId);
}
