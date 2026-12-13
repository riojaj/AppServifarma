package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.DetalleOrdenCompra;
import com.example.proyecto.app.entity.OrdenCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface DetalleOrdenCompraRepository extends JpaRepository<DetalleOrdenCompra, Integer> {

    @Query("SELECT d.producto.id, COALESCE(SUM(d.cantidadSolicitada), 0) FROM DetalleOrdenCompra d "
            + "WHERE d.ordenCompra.estado IN :estados GROUP BY d.producto.id")
    List<Object[]> sumPedidosAbiertosAgrupados(@Param("estados") Collection<OrdenCompra.EstadoOrden> estados);

    /** Último detalle creado: sirve para calcular el siguiente código de lote automático. */
    java.util.Optional<DetalleOrdenCompra> findTopByOrderByIdDesc();
}
