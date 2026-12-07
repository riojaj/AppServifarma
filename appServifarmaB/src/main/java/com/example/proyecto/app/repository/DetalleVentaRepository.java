package com.example.proyecto.app.repository;

import com.example.proyecto.app.dto.projection.CategoriaTopProjection;
import com.example.proyecto.app.dto.projection.ItemRotacionProjection;
import com.example.proyecto.app.dto.projection.ProductoMargenProjection;
import com.example.proyecto.app.dto.projection.ProductoTopProjection;
import com.example.proyecto.app.dto.projection.ResumenDetalleCategoriaProjection;
import com.example.proyecto.app.dto.projection.ResumenRotacionProjection;
import com.example.proyecto.app.dto.projection.SerieDiariaProjection;
import com.example.proyecto.app.dto.projection.ValorPeriodoProjection;
import com.example.proyecto.app.entity.DetalleVenta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Integer> {

    String AGREGADO_LOTES =
            "SELECT l.id AS loteId, l.lote AS lote, p.id AS productoId, p.nombre AS productoNombre, " +
            "p.codigo_barras AS codigoBarras, c.id AS categoriaId, c.nombre AS categoriaNombre, " +
            "l.fecha_ingreso AS fechaIngreso, DATEDIFF(:hoy, l.fecha_ingreso) AS diasAlmacenado, " +
            "COALESCE(SUM(CASE WHEN v.fecha BETWEEN :inicio AND :fin THEN dv.cantidad ELSE 0 END), 0) AS unidadesVendidas, " +
            "ROUND(COALESCE(SUM(CASE WHEN v.fecha BETWEEN :inicio AND :fin THEN dv.cantidad ELSE 0 END), 0) / :diasPeriodo, 2) AS unidadesPorDia, " +
            "MAX(CASE WHEN v.fecha >= :fechaCorteBaja THEN v.fecha END) AS ultimaVenta, " +
            "CASE WHEN MAX(CASE WHEN v.fecha >= :fechaCorteBaja THEN v.fecha END) IS NULL THEN NULL " +
            "ELSE DATEDIFF(:hoy, DATE(MAX(CASE WHEN v.fecha >= :fechaCorteBaja THEN v.fecha END))) END AS diasSinVentas, " +
            "CASE WHEN MAX(CASE WHEN v.fecha >= :fechaCorteBaja THEN v.fecha END) IS NULL THEN 'Baja' " +
            "WHEN ROUND(COALESCE(SUM(CASE WHEN v.fecha BETWEEN :inicio AND :fin THEN dv.cantidad ELSE 0 END), 0) / :diasPeriodo, 2) >= :corteAlta THEN 'Alta' " +
            "WHEN ROUND(COALESCE(SUM(CASE WHEN v.fecha BETWEEN :inicio AND :fin THEN dv.cantidad ELSE 0 END), 0) / :diasPeriodo, 2) >= :corteMedia THEN 'Media' " +
            "ELSE 'Baja' END AS rotacion " +
            "FROM lotes l " +
            "JOIN productos p ON p.id = l.producto_id " +
            "LEFT JOIN categorias c ON c.id = p.categoria_id " +
            "LEFT JOIN detalle_ventas dv ON dv.lote_id = l.id " +
            "LEFT JOIN ventas v ON v.id = dv.venta_id AND v.estado = 'completada' AND v.fecha >= :fechaMinimaConsulta " +
            "WHERE (:categoriaId IS NULL OR c.id = :categoriaId) " +
            "GROUP BY l.id, l.lote, p.id, p.nombre, p.codigo_barras, c.id, c.nombre, l.fecha_ingreso";

    String AGREGADO_PRODUCTOS =
            "SELECT a.productoId AS productoId, a.productoNombre AS productoNombre, a.codigoBarras AS codigoBarras, " +
            "NULL AS loteId, NULL AS lote, a.categoriaId AS categoriaId, a.categoriaNombre AS categoriaNombre, " +
            "MIN(a.fechaIngreso) AS fechaIngreso, DATEDIFF(:hoy, MIN(a.fechaIngreso)) AS diasAlmacenado, " +
            "COALESCE(SUM(a.unidadesVendidas), 0) AS unidadesVendidas, " +
            "ROUND(COALESCE(SUM(a.unidadesVendidas), 0) / :diasPeriodo, 2) AS unidadesPorDia, " +
            "MAX(a.ultimaVenta) AS ultimaVenta, " +
            "CASE WHEN MAX(a.ultimaVenta) IS NULL THEN NULL " +
            "ELSE DATEDIFF(:hoy, DATE(MAX(a.ultimaVenta))) END AS diasSinVentas, " +
            "CASE WHEN MAX(a.ultimaVenta) IS NULL THEN 'Baja' " +
            "WHEN ROUND(COALESCE(SUM(a.unidadesVendidas), 0) / :diasPeriodo, 2) >= :corteAlta THEN 'Alta' " +
            "WHEN ROUND(COALESCE(SUM(a.unidadesVendidas), 0) / :diasPeriodo, 2) >= :corteMedia THEN 'Media' " +
            "ELSE 'Baja' END AS rotacion " +
            "FROM (" + AGREGADO_LOTES + ") a " +
            "GROUP BY a.productoId, a.productoNombre, a.codigoBarras, a.categoriaId, a.categoriaNombre";

    String ORDEN_ROTACION =
            "CASE WHEN :ascendente = 1 AND :orden = 'productoNombre' THEN rot.productoNombre END ASC, " +
            "CASE WHEN :ascendente = 0 AND :orden = 'productoNombre' THEN rot.productoNombre END DESC, " +
            "CASE WHEN :ascendente = 1 AND :orden = 'lote' THEN rot.lote END ASC, " +
            "CASE WHEN :ascendente = 0 AND :orden = 'lote' THEN rot.lote END DESC, " +
            "CASE WHEN :ascendente = 1 AND :orden = 'categoriaNombre' THEN rot.categoriaNombre END ASC, " +
            "CASE WHEN :ascendente = 0 AND :orden = 'categoriaNombre' THEN rot.categoriaNombre END DESC, " +
            "CASE WHEN :ascendente = 1 AND :orden = 'unidadesVendidas' THEN rot.unidadesVendidas END ASC, " +
            "CASE WHEN :ascendente = 0 AND :orden = 'unidadesVendidas' THEN rot.unidadesVendidas END DESC, " +
            "CASE WHEN :ascendente = 1 AND :orden = 'unidadesPorDia' THEN rot.unidadesPorDia END ASC, " +
            "CASE WHEN :ascendente = 0 AND :orden = 'unidadesPorDia' THEN rot.unidadesPorDia END DESC, " +
            "CASE WHEN :ascendente = 1 AND :orden = 'diasAlmacenado' THEN rot.diasAlmacenado END ASC, " +
            "CASE WHEN :ascendente = 0 AND :orden = 'diasAlmacenado' THEN rot.diasAlmacenado END DESC, " +
            "CASE WHEN :ascendente = 1 AND :orden = 'diasSinVentas' THEN rot.diasSinVentas END ASC, " +
            "CASE WHEN :ascendente = 0 AND :orden = 'diasSinVentas' THEN rot.diasSinVentas END DESC, " +
            "CASE WHEN :ascendente = 1 AND :orden = 'rotacion' THEN rot.rotacion END ASC, " +
            "CASE WHEN :ascendente = 0 AND :orden = 'rotacion' THEN rot.rotacion END DESC, " +
            "CASE WHEN :ascendente = 1 AND :orden = 'fechaIngreso' THEN rot.fechaIngreso END ASC, " +
            "CASE WHEN :ascendente = 0 AND :orden = 'fechaIngreso' THEN rot.fechaIngreso END DESC, " +
            "rot.productoId ASC, rot.loteId ASC";

    /**
     * Obtiene todos los detalles de una venta específica (por ID de venta).
     * Útil para mostrar el detalle de una boleta o factura.
     */
    List<DetalleVenta> findByVentaId(Integer ventaId);

    /**
     * Obtiene todos los detalles de una venta, ordenados por ID de detalle (orden de ingreso).
     */
    List<DetalleVenta> findByVentaIdOrderByIdAsc(Integer ventaId);

    /**
     * Obtiene todos los detalles que corresponden a un lote específico.
     * Útil para saber en qué ventas se ha usado un lote (trazabilidad).
     */
    List<DetalleVenta> findByLoteId(Integer loteId);

    /**
     * Obtiene el subtotal total de una venta específica.
     */
    @Query("SELECT COALESCE(SUM(d.subtotal), 0) FROM DetalleVenta d WHERE d.venta.id = :ventaId")
    BigDecimal sumSubtotalByVentaId(@Param("ventaId") Integer ventaId);

    /**
     * Obtiene el costo total de compra de una venta (cantidad * costo unitario del lote).
     */
    @Query("SELECT COALESCE(SUM(d.cantidad * d.precioCompraUnitario), 0) FROM DetalleVenta d WHERE d.venta.id = :ventaId")
    BigDecimal sumCostoCompraByVentaId(@Param("ventaId") Integer ventaId);

    /**
     * Obtiene la cantidad total de productos vendidos en una venta.
     */
    @Query("SELECT COALESCE(SUM(d.cantidad), 0) FROM DetalleVenta d WHERE d.venta.id = :ventaId")
    Integer sumCantidadByVentaId(@Param("ventaId") Integer ventaId);

    /**
     * Cuenta cuántas unidades de un producto (identificado por lote) se han vendido en total.
     */
    @Query("SELECT COALESCE(SUM(d.cantidad), 0) FROM DetalleVenta d WHERE d.lote.id = :loteId")
    Integer sumCantidadByLoteId(@Param("loteId") Integer loteId);

    /**
     * Costo de las unidades vendidas. Se filtra por la fecha de la venta, no por created_at,
     * para que coincida con el período usado para los ingresos (RF11).
     */
    @Query("SELECT COALESCE(SUM(d.cantidad * d.precioCompraUnitario), 0) FROM DetalleVenta d " +
           "WHERE d.venta.fecha BETWEEN :inicio AND :fin AND d.venta.estado = 'completada'")
    BigDecimal sumCostoCompraByFechaBetween(@Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);

    /**
     * Rentabilidad por categoría usando la misma fecha de venta y el costo unitario por unidad vendida.
     */
    @Query("SELECT c.nombre, SUM(d.cantidad * d.precioUnitarioVenta), SUM(d.cantidad * d.precioCompraUnitario) " +
           "FROM DetalleVenta d JOIN d.lote l JOIN l.producto p JOIN p.categoria c JOIN d.venta v " +
           "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
           "GROUP BY c.nombre")
    List<Object[]> findRentabilidadPorCategoria(@Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin);

    @Query("SELECT p.id, p.nombre, SUM(d.cantidad), SUM(d.cantidad * d.precioUnitarioVenta) " +
           "FROM DetalleVenta d JOIN d.lote l JOIN l.producto p JOIN d.venta v " +
           "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
           "GROUP BY p.id, p.nombre " +
           "ORDER BY SUM(d.cantidad) DESC")
    List<Object[]> findTopProductosVendidos(@Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin,
                                            @Param("limite") int limite);

    /**
     * Página de lotes del reporte RF15. La agregación y la clasificación se hacen en SQL;
     * solo se devuelven las filas de la página solicitada.
     */
    @Query(value = "SELECT rot.* FROM (" + AGREGADO_LOTES + ") rot ORDER BY " + ORDEN_ROTACION +
                   " LIMIT :size OFFSET :offset", nativeQuery = true)
    List<ItemRotacionProjection> findPaginaLotes(@Param("inicio") LocalDateTime inicio,
                                                 @Param("fin") LocalDateTime fin,
                                                 @Param("fechaMinimaConsulta") LocalDateTime fechaMinimaConsulta,
                                                 @Param("fechaCorteBaja") LocalDateTime fechaCorteBaja,
                                                 @Param("hoy") LocalDate hoy,
                                                 @Param("diasPeriodo") long diasPeriodo,
                                                 @Param("corteAlta") BigDecimal corteAlta,
                                                 @Param("corteMedia") BigDecimal corteMedia,
                                                 @Param("categoriaId") Integer categoriaId,
                                                 @Param("orden") String orden,
                                                 @Param("ascendente") int ascendente,
                                                 @Param("size") int size,
                                                 @Param("offset") int offset);

    /**
     * Página de productos del reporte RF15 usando la misma definición de rotación que la vista de lotes.
     */
    @Query(value = "SELECT rot.* FROM (" + AGREGADO_PRODUCTOS + ") rot ORDER BY " + ORDEN_ROTACION +
                   " LIMIT :size OFFSET :offset", nativeQuery = true)
    List<ItemRotacionProjection> findPaginaProductos(@Param("inicio") LocalDateTime inicio,
                                                     @Param("fin") LocalDateTime fin,
                                                     @Param("fechaMinimaConsulta") LocalDateTime fechaMinimaConsulta,
                                                     @Param("fechaCorteBaja") LocalDateTime fechaCorteBaja,
                                                     @Param("hoy") LocalDate hoy,
                                                     @Param("diasPeriodo") long diasPeriodo,
                                                     @Param("corteAlta") BigDecimal corteAlta,
                                                     @Param("corteMedia") BigDecimal corteMedia,
                                                     @Param("categoriaId") Integer categoriaId,
                                                     @Param("orden") String orden,
                                                     @Param("ascendente") int ascendente,
                                                     @Param("size") int size,
                                                     @Param("offset") int offset);

    /**
     * Resumen agregado del reporte RF15: totales, unidades y conteo por clasificación.
     */
    @Query(value =
            "SELECT 'productos' AS tipo, r.rotacion AS rotacion, COUNT(*) AS cantidad, " +
            "COALESCE(SUM(r.unidadesVendidas), 0) AS unidadesVendidas FROM (" + AGREGADO_PRODUCTOS + ") r GROUP BY r.rotacion " +
            "UNION ALL " +
            "SELECT 'lotes' AS tipo, r.rotacion AS rotacion, COUNT(*) AS cantidad, " +
            "COALESCE(SUM(r.unidadesVendidas), 0) AS unidadesVendidas FROM (" + AGREGADO_LOTES + ") r GROUP BY r.rotacion",
            nativeQuery = true)
    List<ResumenRotacionProjection> findResumenRotacion(@Param("inicio") LocalDateTime inicio,
                                                         @Param("fin") LocalDateTime fin,
                                                         @Param("fechaMinimaConsulta") LocalDateTime fechaMinimaConsulta,
                                                         @Param("fechaCorteBaja") LocalDateTime fechaCorteBaja,
                                                         @Param("hoy") LocalDate hoy,
                                                         @Param("diasPeriodo") long diasPeriodo,
                                                         @Param("corteAlta") BigDecimal corteAlta,
                                                         @Param("corteMedia") BigDecimal corteMedia,
                                                         @Param("categoriaId") Integer categoriaId);

    @Query(value = "SELECT DATE(v.fecha) AS periodo, COALESCE(SUM(dv.cantidad * dv.precio_compra_unitario), 0) AS total " +
            "FROM detalle_ventas dv JOIN ventas v ON v.id = dv.venta_id " +
            "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY DATE(v.fecha) ORDER BY periodo", nativeQuery = true)
    List<ValorPeriodoProjection> findCostosRentabilidadPorDia(@Param("inicio") LocalDateTime inicio,
                                                              @Param("fin") LocalDateTime fin);

    @Query(value = "SELECT DATE_FORMAT(v.fecha, '%Y-%m') AS periodo, " +
            "COALESCE(SUM(dv.cantidad * dv.precio_compra_unitario), 0) AS total " +
            "FROM detalle_ventas dv JOIN ventas v ON v.id = dv.venta_id " +
            "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY DATE_FORMAT(v.fecha, '%Y-%m') ORDER BY periodo", nativeQuery = true)
    List<ValorPeriodoProjection> findCostosRentabilidadPorMes(@Param("inicio") LocalDateTime inicio,
                                                              @Param("fin") LocalDateTime fin);

    @Query(value =
            "SELECT p.id AS productoId, p.nombre AS productoNombre, c.nombre AS categoriaNombre, " +
            "SUM(dv.cantidad * dv.precio_unitario_venta) AS ingresos, " +
            "SUM(dv.cantidad * dv.precio_compra_unitario) AS costos, " +
            "SUM(dv.cantidad * dv.precio_unitario_venta) - SUM(dv.cantidad * dv.precio_compra_unitario) AS margen, " +
            "COALESCE(SUM(dv.cantidad), 0) AS unidadesVendidas " +
            "FROM detalle_ventas dv " +
            "JOIN ventas v ON v.id = dv.venta_id " +
            "JOIN lotes l ON l.id = dv.lote_id " +
            "JOIN productos p ON p.id = l.producto_id " +
            "LEFT JOIN categorias c ON c.id = p.categoria_id " +
            "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY p.id, p.nombre, c.nombre " +
            "ORDER BY margen DESC LIMIT :limite", nativeQuery = true)
    List<ProductoMargenProjection> findProductosMayorMargen(@Param("inicio") LocalDateTime inicio,
                                                            @Param("fin") LocalDateTime fin,
                                                            @Param("limite") int limite);

    @Query(value =
            "SELECT p.id AS productoId, p.nombre AS productoNombre, c.nombre AS categoriaNombre, " +
            "SUM(dv.cantidad * dv.precio_unitario_venta) AS ingresos, " +
            "SUM(dv.cantidad * dv.precio_compra_unitario) AS costos, " +
            "SUM(dv.cantidad * dv.precio_unitario_venta) - SUM(dv.cantidad * dv.precio_compra_unitario) AS margen, " +
            "COALESCE(SUM(dv.cantidad), 0) AS unidadesVendidas " +
            "FROM detalle_ventas dv " +
            "JOIN ventas v ON v.id = dv.venta_id " +
            "JOIN lotes l ON l.id = dv.lote_id " +
            "JOIN productos p ON p.id = l.producto_id " +
            "LEFT JOIN categorias c ON c.id = p.categoria_id " +
            "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY p.id, p.nombre, c.nombre " +
            "ORDER BY margen ASC LIMIT :limite", nativeQuery = true)
    List<ProductoMargenProjection> findProductosMenorMargen(@Param("inicio") LocalDateTime inicio,
                                                             @Param("fin") LocalDateTime fin,
                                                             @Param("limite") int limite);

    @Query(value = "SELECT p.id AS productoId, p.nombre AS productoNombre, " +
            "COALESCE(SUM(dv.cantidad), 0) AS cantidadVendida, " +
            "COALESCE(SUM(dv.cantidad * dv.precio_unitario_venta), 0) AS totalFacturado " +
            "FROM detalle_ventas dv " +
            "JOIN ventas v ON v.id = dv.venta_id " +
            "JOIN lotes l ON l.id = dv.lote_id " +
            "JOIN productos p ON p.id = l.producto_id " +
            "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY p.id, p.nombre ORDER BY cantidadVendida DESC, totalFacturado DESC LIMIT :limite",
            nativeQuery = true)
    List<ProductoTopProjection> findTopProductosAnalisis(@Param("inicio") LocalDateTime inicio,
                                                         @Param("fin") LocalDateTime fin,
                                                         @Param("limite") int limite);

    @Query("SELECT COALESCE(SUM(d.cantidad * d.precioCompraUnitario), 0) FROM DetalleVenta d " +
           "JOIN d.venta v JOIN d.lote l JOIN l.producto p " +
           "WHERE v.fecha >= :inicio AND v.fecha < :fin AND v.estado = 'completada' " +
           "AND (:categoriaId IS NULL OR p.categoria.id = :categoriaId)")
    BigDecimal sumCostoCompraSemio(@Param("inicio") LocalDateTime inicio, @Param("fin") LocalDateTime fin,
                                   @Param("categoriaId") Integer categoriaId);

    @Query(value = "SELECT COALESCE(SUM(dv.cantidad * dv.precio_unitario_venta), 0) AS ingresos, " +
            "COALESCE(SUM(dv.cantidad * dv.precio_compra_unitario), 0) AS costo, " +
            "COUNT(DISTINCT dv.venta_id) AS transacciones " +
            "FROM detalle_ventas dv " +
            "JOIN ventas v ON v.id = dv.venta_id " +
            "JOIN lotes l ON l.id = dv.lote_id " +
            "JOIN productos p ON p.id = l.producto_id " +
            "WHERE v.fecha >= :inicio AND v.fecha < :fin AND v.estado = 'completada' " +
            "AND p.categoria_id = :categoriaId", nativeQuery = true)
    ResumenDetalleCategoriaProjection findResumenCategoria(@Param("inicio") LocalDateTime inicio,
                                                           @Param("fin") LocalDateTime fin,
                                                           @Param("categoriaId") Integer categoriaId);

    @Query(value = "SELECT DATE(v.fecha) AS periodo, " +
            "COALESCE(SUM(dv.cantidad * dv.precio_unitario_venta), 0) AS total, " +
            "COUNT(DISTINCT v.id) AS transacciones " +
            "FROM detalle_ventas dv " +
            "JOIN ventas v ON v.id = dv.venta_id " +
            "JOIN lotes l ON l.id = dv.lote_id " +
            "JOIN productos p ON p.id = l.producto_id " +
            "WHERE v.fecha >= :inicio AND v.fecha < :fin AND v.estado = 'completada' " +
            "AND p.categoria_id = :categoriaId " +
            "GROUP BY DATE(v.fecha) ORDER BY periodo", nativeQuery = true)
    List<SerieDiariaProjection> findSerieDiariaCategoria(@Param("inicio") LocalDateTime inicio,
                                                         @Param("fin") LocalDateTime fin,
                                                         @Param("categoriaId") Integer categoriaId);

    @Query(value =
            "SELECT p.id AS productoId, p.nombre AS productoNombre, c.nombre AS categoriaNombre, " +
            "SUM(dv.cantidad * dv.precio_unitario_venta) AS ingresos, " +
            "SUM(dv.cantidad * dv.precio_compra_unitario) AS costos, " +
            "SUM(dv.cantidad * dv.precio_unitario_venta) - SUM(dv.cantidad * dv.precio_compra_unitario) AS margen, " +
            "COALESCE(SUM(dv.cantidad), 0) AS unidadesVendidas " +
            "FROM detalle_ventas dv " +
            "JOIN ventas v ON v.id = dv.venta_id " +
            "JOIN lotes l ON l.id = dv.lote_id " +
            "JOIN productos p ON p.id = l.producto_id " +
            "LEFT JOIN categorias c ON c.id = p.categoria_id " +
            "WHERE v.fecha >= :inicio AND v.fecha < :fin AND v.estado = 'completada' " +
            "AND (:categoriaId IS NULL OR p.categoria_id = :categoriaId) " +
            "GROUP BY p.id, p.nombre, c.nombre " +
            "ORDER BY unidadesVendidas DESC, margen DESC LIMIT :limite", nativeQuery = true)
    List<ProductoMargenProjection> findTopProductosGerencial(@Param("inicio") LocalDateTime inicio,
                                                             @Param("fin") LocalDateTime fin,
                                                             @Param("categoriaId") Integer categoriaId,
                                                             @Param("limite") int limite);

    @Query(value = "SELECT COALESCE(c.nombre, 'Sin categoría') AS categoriaNombre, " +
            "COALESCE(SUM(dv.cantidad * dv.precio_unitario_venta), 0) AS totalFacturado, " +
            "COALESCE(SUM(dv.cantidad), 0) AS unidadesVendidas " +
            "FROM detalle_ventas dv " +
            "JOIN ventas v ON v.id = dv.venta_id " +
            "JOIN lotes l ON l.id = dv.lote_id " +
            "JOIN productos p ON p.id = l.producto_id " +
            "LEFT JOIN categorias c ON c.id = p.categoria_id " +
            "WHERE v.fecha BETWEEN :inicio AND :fin AND v.estado = 'completada' " +
            "GROUP BY c.id, COALESCE(c.nombre, 'Sin categoría') ORDER BY totalFacturado DESC LIMIT :limite",
            nativeQuery = true)
    List<CategoriaTopProjection> findTopCategoriasAnalisis(@Param("inicio") LocalDateTime inicio,
                                                           @Param("fin") LocalDateTime fin,
                                                           @Param("limite") int limite);
}
