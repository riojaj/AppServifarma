package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.AuditoriaEvento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Repository
public interface AuditoriaEventoRepository
        extends JpaRepository<AuditoriaEvento, Long>, JpaSpecificationExecutor<AuditoriaEvento> {

    /**
     * Elimina los registros anteriores al límite indicado.
     * Usado únicamente por la tarea de retención configurada en parametros_sistema.
     */
    @Modifying
    @Transactional
    @Query("DELETE FROM AuditoriaEvento a WHERE a.fechaHora < :limite")
    int purgarAnteriores(@Param("limite") LocalDateTime limite);
}
