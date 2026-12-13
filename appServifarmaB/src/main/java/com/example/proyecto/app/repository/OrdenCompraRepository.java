package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.OrdenCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Integer> {

    List<OrdenCompra> findAllByOrderByFechaCreacionDesc();

    List<OrdenCompra> findByEstadoOrderByFechaCreacionDesc(OrdenCompra.EstadoOrden estado);

    /**
     * RF31: valida que una factura/guía no se registre dos veces para el mismo proveedor.
     * (La unicidad se garantiza en el servicio con DuplicadoException; no se usa índice
     * UNIQUE en la base de datos para poder admitir facturas con varios productos.)
     */
    boolean existsByProveedorIdAndNumeroFactura(Integer proveedorId, String numeroFactura);

    /** Última orden creada: sirve para calcular la siguiente factura automática. */
    java.util.Optional<OrdenCompra> findTopByOrderByIdDesc();
}
