package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.Lote;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface LoteRepository extends JpaRepository<Lote, Integer> {

    // ==============================
    // ✅ NUEVO: VALIDACIÓN DE FACTURA (RF31)
    // ==============================
    
    /**
     * Verifica si ya existe un lote registrado con el mismo número de factura 
     * para el mismo proveedor. Evita duplicidad de facturas.
     */
    boolean existsByProveedorIdAndNumeroFactura(Integer proveedorId, String numeroFactura);

    // ==============================
    // MÉTODOS PARA LÓGICA FEFO
    // ==============================

    /**
     * Obtiene los lotes activos de un producto, ordenados por fecha de vencimiento (más próximo primero).
     * Esencial para la lógica FEFO (First Expired, First Out) al momento de vender.
     */
    List<Lote> findByProductoIdAndEstadoOrderByFechaVencimientoAsc(Integer productoId, Lote.EstadoLote estado);

    /**
     * Obtiene el lote más próximo a vencer (activo) de un producto.
     * Útil para seleccionar el lote a descontar en una venta.
     */
    Optional<Lote> findFirstByProductoIdAndEstadoOrderByFechaVencimientoAsc(Integer productoId, Lote.EstadoLote estado);

    // ==============================
    // CONSULTAS DE STOCK
    // ==============================

    /**
     * Obtiene todos los lotes activos de un producto.
     */
    List<Lote> findByProductoIdAndEstado(Integer productoId, Lote.EstadoLote estado);

    /**
     * Suma la cantidad total de un producto en lotes activos.
     * Retorna 0 si no hay lotes o todos están agotados/vencidos.
     */
    @Query("SELECT COALESCE(SUM(l.cantidad), 0) FROM Lote l WHERE l.producto.id = :productoId AND l.estado = :estado")
    Integer sumCantidadByProductoIdAndEstado(@Param("productoId") Integer productoId, @Param("estado") Lote.EstadoLote estado);

    @Query("SELECT l.producto.id, COALESCE(SUM(l.cantidad), 0) FROM Lote l " +
            "WHERE l.estado = :estado GROUP BY l.producto.id")
    List<Object[]> sumStockAgrupado(@Param("estado") Lote.EstadoLote estado);

    /**
     * Verifica si un producto tiene al menos un lote activo con stock disponible.
     */
    boolean existsByProductoIdAndEstadoAndCantidadGreaterThan(Integer productoId, Lote.EstadoLote estado, int cantidadMinima);

    // ==============================
    // CONSULTAS POR ESTADO Y FECHAS
    // ==============================

    /**
     * Obtiene todos los lotes con un estado específico (activo, vencido, deteriorado, agotado).
     */
    List<Lote> findByEstado(Lote.EstadoLote estado);

    /**
     * Obtiene lotes con fecha de vencimiento anterior a la fecha actual (lotes vencidos).
     * Útil para tareas programadas que actualicen el estado a "vencido".
     */
    List<Lote> findByFechaVencimientoBeforeAndEstadoNot(LocalDate fecha, Lote.EstadoLote estadoExcluido);

    /**
     * Obtiene lotes con fecha de vencimiento en un rango (para alertas de vencimiento).
     * Ejemplo: lotes que vencen en los próximos 30 días.
     */
    List<Lote> findByFechaVencimientoBetweenAndEstado(LocalDate inicio, LocalDate fin, Lote.EstadoLote estado);

    /**
     * Obtiene lotes ingresados hasta una fecha, con producto y fabricante para reportes.
     */
    @Query("SELECT l FROM Lote l JOIN FETCH l.producto p LEFT JOIN FETCH p.fabricante WHERE l.fechaIngreso < :fechaLimiteExclusiva")
    List<Lote> findForReporteDigemit(@Param("fechaLimiteExclusiva") LocalDate fechaLimiteExclusiva);

    /**
     * Suma el costo de lotes vencidos en un rango de fechas de vencimiento.
     */
    @Query("SELECT COALESCE(SUM(l.precioCompra * l.cantidad), 0) FROM Lote l " +
           "WHERE l.fechaVencimiento BETWEEN :inicio AND :fin AND l.estado = :estado")
    BigDecimal sumCostoLotesVencidosByFechaVencimientoBetweenAndEstado(@Param("inicio") LocalDate inicio,
                                                                       @Param("fin") LocalDate fin,
                                                                       @Param("estado") Lote.EstadoLote estado);

    /**
     * Obtiene todos los lotes de un proveedor específico.
     */
    List<Lote> findByProveedorId(Integer proveedorId);

    /**
     * Obtiene lotes por número de lote (coincidencia exacta).
     */
    Optional<Lote> findByLote(String lote);

    /**
     * Obtiene lotes cuyo número de lote contenga la cadena (búsqueda parcial).
     */
    List<Lote> findByLoteContaining(String lote);

    // ==============================
    // CONSULTAS PARA AUDITORÍA Y REPORTES
    // ==============================

    /**
     * Obtiene todos los lotes de un producto, ordenados por fecha de ingreso (más reciente primero).
     */
    List<Lote> findByProductoIdOrderByFechaIngresoDesc(Integer productoId);

    /**
     * Obtiene la cantidad total de lotes activos que tienen stock (cantidad > 0).
     */
    @Query("SELECT COUNT(l) FROM Lote l WHERE l.estado = :estado AND l.cantidad > 0")
    Long countLotesActivosConStock(@Param("estado") Lote.EstadoLote estado);

    // ==============================
    // ACTUALIZACIONES MASIVAS (con @Modifying)
    // ==============================

    /**
     * Actualiza el estado de un lote a "agotado" cuando la cantidad llega a 0.
     * Se usa en el servicio de ventas después de descontar stock.
     */
    @Modifying
    @Transactional
    @Query("UPDATE Lote l SET l.estado = :nuevoEstado WHERE l.id = :loteId AND l.cantidad = 0")
    int actualizarEstadoAAgotado(@Param("loteId") Integer loteId, @Param("nuevoEstado") Lote.EstadoLote nuevoEstado);

    /**
     * Actualiza el estado de todos los lotes con fecha de vencimiento anterior a la fecha actual a "vencido".
     * Útil para tareas programadas (batch) que se ejecuten diariamente.
     */
    @Modifying
    @Transactional
    @Query("UPDATE Lote l SET l.estado = :estadoVencido WHERE l.fechaVencimiento < :fechaActual AND l.estado != :estadoVencido")
    int marcarLotesVencidos(@Param("fechaActual") LocalDate fechaActual, @Param("estadoVencido") Lote.EstadoLote estadoVencido);
    
    /**
     * Cuenta cuántos lotes tiene un producto.
     * Útil para validar si se puede eliminar un producto (integridad referencial).
     */
    @Query("SELECT COUNT(l) FROM Lote l WHERE l.producto.id = :productoId")
    long countByProductoId(@Param("productoId") Integer productoId);

    /**
     * Consulta agregada para alertas (RF06): lotes con stock que vencen dentro
     * del rango indicado. No carga entidades ni relaciones.
     */
    @Query("SELECT l.id, l.lote, l.producto.id, l.producto.nombre, l.cantidad, l.fechaVencimiento " +
           "FROM Lote l WHERE l.cantidad > 0 AND l.fechaVencimiento >= :hoy " +
           "AND l.fechaVencimiento <= :limite ORDER BY l.fechaVencimiento ASC, l.id ASC")
    List<Object[]> findLotesProximosVencimientoConStock(@Param("hoy") LocalDate hoy,
                                                        @Param("limite") LocalDate limite);

    /**
     * Consulta agregada para alertas (RF06): lotes con stock y fecha de
     * vencimiento anterior a hoy.
     */
    @Query("SELECT l.id, l.lote, l.producto.id, l.producto.nombre, l.cantidad, l.fechaVencimiento " +
           "FROM Lote l WHERE l.cantidad > 0 AND l.fechaVencimiento < :hoy " +
           "ORDER BY l.fechaVencimiento ASC, l.id ASC")
    List<Object[]> findLotesVencidosConStock(@Param("hoy") LocalDate hoy);

    @Query("SELECT SUM(CASE WHEN l.fechaVencimiento < :hoy THEN 1 ELSE 0 END) AS vencidos, " +
            "SUM(CASE WHEN l.fechaVencimiento >= :hoy AND l.fechaVencimiento <= :limite30 THEN 1 ELSE 0 END) AS proximos30, " +
            "SUM(CASE WHEN l.fechaVencimiento >= :hoy AND l.fechaVencimiento <= :limite60 THEN 1 ELSE 0 END) AS proximos60, " +
            "SUM(CASE WHEN l.fechaVencimiento >= :hoy AND l.fechaVencimiento <= :limite90 THEN 1 ELSE 0 END) AS proximos90 " +
            "FROM Lote l WHERE l.cantidad > 0")
    com.example.proyecto.app.dto.projection.ConteosVencimientoProjection conteosVencimientoGerencial(
            @Param("hoy") LocalDate hoy, @Param("limite30") LocalDate limite30,
            @Param("limite60") LocalDate limite60, @Param("limite90") LocalDate limite90);

    @Query(value = "SELECT l.id, l.lote, p.id, p.nombre, l.cantidad, l.fecha_vencimiento " +
            "FROM lotes l JOIN productos p ON p.id = l.producto_id " +
            "WHERE l.cantidad > 0 AND l.fecha_vencimiento <= :limiteMaximo " +
            "ORDER BY l.fecha_vencimiento ASC, l.id ASC LIMIT 10", nativeQuery = true)
    List<Object[]> findTop10UrgentesGerencial(@Param("limiteMaximo") LocalDate limiteMaximo);

    @Query("SELECT COALESCE(SUM(l.precioCompra * l.cantidad), 0) FROM Lote l " +
            "WHERE l.fechaVencimiento >= :inicio AND l.fechaVencimiento < :fin AND l.estado = :estado " +
            "AND (:categoriaId IS NULL OR l.producto.categoria.id = :categoriaId)")
    BigDecimal sumCostoLotesVencidosSemio(@Param("inicio") LocalDate inicio, @Param("fin") LocalDate fin,
                                          @Param("estado") Lote.EstadoLote estado,
                                          @Param("categoriaId") Integer categoriaId);

    /**
     * Obtiene lotes activos que tienen una cantidad específica (ej. 0 para agotados).
     */
    List<Lote> findByEstadoAndCantidad(Lote.EstadoLote estado, int cantidad);

    /**
     * Obtiene lotes activos con cantidad mayor a un valor específico (ej. > 0 para stock disponible).
     */
    List<Lote> findByEstadoAndCantidadGreaterThan(Lote.EstadoLote estado, int cantidad);
    
    List<Lote> findByProductoId(Integer productoId);

    /**
     * RF36: lotes con stock disponible de un producto ordenados por FEFO.
     */
    List<Lote> findByProductoIdAndEstadoAndCantidadGreaterThanOrderByFechaVencimientoAsc(
            Integer productoId, Lote.EstadoLote estado, int cantidad);

    /**
     * RF36: bloquea la fila del lote para actualizar su stock de forma segura.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM Lote l WHERE l.id = :id")
    Optional<Lote> findByIdForUpdate(@Param("id") Integer id);
}