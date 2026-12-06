package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.entity.SerieComprobante;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SerieComprobanteRepository extends JpaRepository<SerieComprobante, Long> {

    Optional<SerieComprobante> findByTipoAndSerie(ComprobanteElectronico.TipoComprobante tipo, String serie);

    /**
     * Inserta la serie si no existe. Se usa antes del bloqueo pesimista para que
     * una serie recién configurada pueda emitir su primer comprobante.
     */
    @Modifying
    @Query(value = "INSERT INTO series_comprobante (tipo, serie, ultimo_correlativo, activa, created_at, updated_at) "
            + "VALUES (:tipo, :serie, 0, TRUE, NOW(), NOW()) "
            + "ON DUPLICATE KEY UPDATE updated_at = updated_at", nativeQuery = true)
    void insertarSiNoExiste(@Param("tipo") String tipo, @Param("serie") String serie);

    /**
     * Bloqueo pesimista de la fila de la serie: garantiza correlativos sin
     * saltos ni duplicados bajo concurrencia.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SerieComprobante s WHERE s.tipo = :tipo AND s.serie = :serie")
    Optional<SerieComprobante> buscarParaActualizar(
            @Param("tipo") ComprobanteElectronico.TipoComprobante tipo,
            @Param("serie") String serie);
}
