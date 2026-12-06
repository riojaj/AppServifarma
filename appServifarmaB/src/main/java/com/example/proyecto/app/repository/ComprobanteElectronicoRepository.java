package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.ComprobanteElectronico;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ComprobanteElectronicoRepository
        extends JpaRepository<ComprobanteElectronico, Long>, JpaSpecificationExecutor<ComprobanteElectronico> {

    boolean existsByVentaIdAndTipoIn(Integer ventaId,
                                     Collection<ComprobanteElectronico.TipoComprobante> tipos);

    Optional<ComprobanteElectronico> findFirstByVentaIdAndTipoInOrderByIdDesc(
            Integer ventaId, Collection<ComprobanteElectronico.TipoComprobante> tipos);

    boolean existsByNotaCreditoId(Integer notaCreditoId);

    Optional<ComprobanteElectronico> findFirstByNotaCreditoId(Integer notaCreditoId);

    List<ComprobanteElectronico> findTop50ByOrderByIdDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ComprobanteElectronico c WHERE c.id = :id")
    Optional<ComprobanteElectronico> buscarParaActualizar(@Param("id") Long id);

    /**
     * IDs de comprobantes pendientes de envío/reintento, del más antiguo al más
     * nuevo. Solo se reclaman después con una actualización condicional.
     */
    @Query("SELECT c.id FROM ComprobanteElectronico c "
            + "WHERE c.estado = :estado "
            + "AND c.estadoEnvio IN :estados "
            + "AND (c.proximoIntento IS NULL OR c.proximoIntento <= :ahora) "
            + "ORDER BY c.fechaEmision, c.id")
    List<Long> buscarIdsParaEnvio(
            @Param("estado") ComprobanteElectronico.EstadoComprobante estado,
            @Param("estados") Collection<ComprobanteElectronico.EstadoEnvio> estados,
            @Param("ahora") LocalDateTime ahora,
            Pageable pageable);

    /**
     * Reclamo atómico: solo un hilo puede pasar un comprobante a ENVIANDO.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ComprobanteElectronico c SET c.estadoEnvio = :enviando, c.fechaEnvio = :ahora "
            + "WHERE c.id = :id AND c.estado = :pendiente AND c.estadoEnvio IN :estados")
    int reclamar(@Param("id") Long id,
                 @Param("pendiente") ComprobanteElectronico.EstadoComprobante pendiente,
                 @Param("estados") Collection<ComprobanteElectronico.EstadoEnvio> estados,
                 @Param("enviando") ComprobanteElectronico.EstadoEnvio enviando,
                 @Param("ahora") LocalDateTime ahora);

    /**
     * Recupera comprobantes que quedaron ENVIANDO porque la aplicación se detuvo
     * a mitad del envío. No incrementa intentos: el proveedor no confirmó nada.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ComprobanteElectronico c SET c.estadoEnvio = :sinConexion, "
            + "c.proximoIntento = :ahora, c.mensajeRespuesta = :mensaje "
            + "WHERE c.estadoEnvio = :enviando AND c.fechaEnvio < :limite")
    int recuperarEstancados(
            @Param("enviando") ComprobanteElectronico.EstadoEnvio enviando,
            @Param("sinConexion") ComprobanteElectronico.EstadoEnvio sinConexion,
            @Param("limite") LocalDateTime limite,
            @Param("ahora") LocalDateTime ahora,
            @Param("mensaje") String mensaje);

    /**
     * Notas de crédito que esperan que el comprobante original sea aceptado.
     */
    @Query("SELECT c FROM ComprobanteElectronico c "
            + "WHERE c.comprobanteReferencia.id = :referenciaId "
            + "AND c.tipo = :tipo "
            + "AND c.estadoEnvio = :estadoEnvio")
    List<ComprobanteElectronico> buscarNotasCreditoEnEspera(
            @Param("referenciaId") Long referenciaId,
            @Param("tipo") ComprobanteElectronico.TipoComprobante tipo,
            @Param("estadoEnvio") ComprobanteElectronico.EstadoEnvio estadoEnvio);

    List<ComprobanteElectronico> findByEstadoAndFechaEmisionBefore(
            ComprobanteElectronico.EstadoComprobante estado, LocalDateTime fecha);

    long countByEstado(ComprobanteElectronico.EstadoComprobante estado);

    long countByEstadoEnvio(ComprobanteElectronico.EstadoEnvio estadoEnvio);

    long countByEstadoAndFechaEmisionBefore(
            ComprobanteElectronico.EstadoComprobante estado, LocalDateTime fecha);
}
