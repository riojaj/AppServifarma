package com.example.proyecto.app.mapper;

import com.example.proyecto.app.config.MapStructConfig;
import com.example.proyecto.app.dto.request.RegistroCompraRequest;
import com.example.proyecto.app.entity.DetalleOrdenCompra;
import com.example.proyecto.app.entity.OrdenCompra;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Mapea el registro de compra (RF31) hacia las entidades OrdenCompra y
 * DetalleOrdenCompra. Las relaciones (Proveedor, Usuario, Producto) y los
 * cálculos (total, estado) se resuelven en el servicio, como se hace en el
 * resto del módulo de compras.
 */
@Mapper(config = MapStructConfig.class)
public interface OrdenCompraMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "fechaCreacion", ignore = true) // la fija @PrePersist
    @Mapping(target = "estado", ignore = true)
    @Mapping(target = "total", ignore = true)
    @Mapping(target = "fechaEnvio", ignore = true)
    @Mapping(target = "canalEnvio", ignore = true)
    @Mapping(target = "numeroFactura", ignore = true) // se normaliza en el servicio
    @Mapping(target = "proveedor", ignore = true)
    @Mapping(target = "usuario", ignore = true)
    @Mapping(target = "detalles", ignore = true)
    OrdenCompra toEntity(RegistroCompraRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "ordenCompra", ignore = true)
    @Mapping(target = "producto", ignore = true)
    @Mapping(target = "cantidadRecibida", ignore = true) // inicia en 0
    @Mapping(source = "cantidad", target = "cantidadSolicitada")
    @Mapping(source = "costoUnitario", target = "precioCompraEstimado")
    DetalleOrdenCompra toDetalle(RegistroCompraRequest.Linea linea);
}
