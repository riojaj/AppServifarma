package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.CorreoCola.EstadoCorreo;
import com.example.proyecto.app.entity.CorreoIntento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CorreoIntentoRepository extends JpaRepository<CorreoIntento, Long> {

    List<CorreoIntento> findByCorreoIdOrderByFechaIntentoDesc(Long correoId);

    @Modifying
    @Transactional
    @Query("DELETE FROM CorreoIntento i WHERE i.correo.id IN "
            + "(SELECT c.id FROM CorreoCola c WHERE c.estado = :estado AND c.fechaEnvio < :limite)")
    int eliminarPorCorreosEnviadosAntes(@Param("estado") EstadoCorreo estado,
                                        @Param("limite") LocalDateTime limite);
}
