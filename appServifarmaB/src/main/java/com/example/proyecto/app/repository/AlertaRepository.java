package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.Alerta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface AlertaRepository extends JpaRepository<Alerta, Integer>, JpaSpecificationExecutor<Alerta> {

    boolean existsByClaveActiva(String claveActiva);

    Optional<Alerta> findByClaveActiva(String claveActiva);

    /**
     * RF36: evita duplicar la alerta de inconsistencia de un lote dentro de la
     * ventana indicada (por ejemplo, 24 horas).
     */
    boolean existsByTipoAndReferenciaAndFechaCreacionAfter(Alerta.TipoAlerta tipo,
                                                           Integer referencia,
                                                           LocalDateTime fecha);

    List<Alerta> findByTipoAndEstadoIn(Alerta.TipoAlerta tipo, Collection<Alerta.EstadoAlerta> estados);

    /** Alertas vigentes de los tipos que alimentan el resumen diario (RF40). */
    List<Alerta> findByEstadoInAndTipoIn(Collection<Alerta.EstadoAlerta> estados,
                                         Collection<Alerta.TipoAlerta> tipos);

    /**
     * Carga en una sola consulta las alertas activas y las creadas desde el
     * corte, para calcular duplicados sin consultar una por una.
     */
    @Query("SELECT a FROM Alerta a WHERE a.estado IN :estados OR a.fechaCreacion >= :desde")
    List<Alerta> findActivasORecientes(@Param("estados") Collection<Alerta.EstadoAlerta> estados,
                                       @Param("desde") LocalDateTime desde);
}
