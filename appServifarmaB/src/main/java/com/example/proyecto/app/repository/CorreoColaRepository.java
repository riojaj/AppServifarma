package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.CorreoCola;
import com.example.proyecto.app.entity.CorreoCola.EstadoCorreo;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CorreoColaRepository
        extends JpaRepository<CorreoCola, Long>, JpaSpecificationExecutor<CorreoCola> {

    Optional<CorreoCola> findByClaveIdempotencia(String claveIdempotencia);

    boolean existsByClaveIdempotencia(String claveIdempotencia);

    @Query("SELECT c FROM CorreoCola c WHERE c.estado = :estado "
            + "AND c.proximoIntento IS NOT NULL AND c.proximoIntento <= :ahora "
            + "ORDER BY c.proximoIntento ASC")
    List<CorreoCola> buscarPendientesVencidos(@Param("estado") EstadoCorreo estado,
                                              @Param("ahora") LocalDateTime ahora,
                                              Pageable pageable);

    @Query("SELECT c FROM CorreoCola c WHERE c.estado = :estado ORDER BY c.fechaCreacion ASC")
    List<CorreoCola> buscarPorEstadoOrdenAntiguedad(@Param("estado") EstadoCorreo estado,
                                                    Pageable pageable);

    /**
     * Reclamo atómico: solo una ejecución puede pasar el correo al estado destino.
     * El UPDATE condicional evita que dos schedulers envíen el mismo correo.
     */
    @Modifying
    @Transactional
    @Query("UPDATE CorreoCola c SET c.estado = :nuevo, c.fechaUltimoIntento = :ahora "
            + "WHERE c.id = :id AND c.estado = :esperado")
    int reclamar(@Param("id") Long id,
                 @Param("esperado") EstadoCorreo esperado,
                 @Param("nuevo") EstadoCorreo nuevo,
                 @Param("ahora") LocalDateTime ahora);

    /**
     * Recupera correos que quedaron ENVIANDO tras una caída del proceso.
     */
    @Modifying
    @Transactional
    @Query("UPDATE CorreoCola c SET c.estado = :pendiente, c.proximoIntento = :ahora "
            + "WHERE c.estado = :enviando "
            + "AND (c.fechaUltimoIntento IS NULL OR c.fechaUltimoIntento < :limite)")
    int recuperarColgados(@Param("pendiente") EstadoCorreo pendiente,
                          @Param("enviando") EstadoCorreo enviando,
                          @Param("ahora") LocalDateTime ahora,
                          @Param("limite") LocalDateTime limite);

    @Query("SELECT c.estado, COUNT(c) FROM CorreoCola c GROUP BY c.estado")
    List<Object[]> contarPorEstado();

    @Modifying
    @Transactional
    @Query("UPDATE CorreoCola c SET c.estado = :pendiente, c.intentos = 0, "
            + "c.proximoIntento = :ahora, c.fechaUltimoIntento = NULL, c.ultimoError = NULL "
            + "WHERE c.id = :id AND (c.estado = :fallido OR c.estado = :espera)")
    int reprogramarReintento(@Param("id") Long id,
                             @Param("pendiente") EstadoCorreo pendiente,
                             @Param("fallido") EstadoCorreo fallido,
                             @Param("espera") EstadoCorreo espera,
                             @Param("ahora") LocalDateTime ahora);

    @Modifying
    @Transactional
    @Query("UPDATE CorreoCola c SET c.estado = :cancelado, c.proximoIntento = NULL "
            + "WHERE c.id = :id AND c.estado = :pendiente")
    int cancelarPendiente(@Param("id") Long id,
                          @Param("cancelado") EstadoCorreo cancelado,
                          @Param("pendiente") EstadoCorreo pendiente);

    @Modifying
    @Transactional
    @Query("DELETE FROM CorreoCola c WHERE c.estado = :estado AND c.fechaEnvio < :limite")
    int eliminarEnviadosAntes(@Param("estado") EstadoCorreo estado,
                              @Param("limite") LocalDateTime limite);
}
