package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.TransferenciaStock;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TransferenciaStockRepository extends JpaRepository<TransferenciaStock, Integer>,
        JpaSpecificationExecutor<TransferenciaStock> {

    long countByEstado(TransferenciaStock.EstadoTransferencia estado);

    List<TransferenciaStock> findByEstadoOrderByFechaSolicitudAsc(TransferenciaStock.EstadoTransferencia estado);

    /**
     * RF37: bloquea pesimísticamente la transferencia para serializar los
     * intentos simultáneos de completar/anular la misma solicitud.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TransferenciaStock t WHERE t.id = :id")
    Optional<TransferenciaStock> findByIdForUpdate(@Param("id") Integer id);
}
