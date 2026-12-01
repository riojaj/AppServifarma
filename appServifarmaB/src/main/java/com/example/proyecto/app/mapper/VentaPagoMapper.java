package com.example.proyecto.app.mapper;

import com.example.proyecto.app.config.MapStructConfig;
import com.example.proyecto.app.dto.response.CobroPagoResponse;
import com.example.proyecto.app.entity.VentaPago;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface VentaPagoMapper {

    @Mapping(source = "venta.id", target = "ventaId")
    @Mapping(target = "mensaje", ignore = true)
    @Mapping(target = "etiqueta",
            expression = "java(Boolean.TRUE.equals(entity.getEsSimulado()) ? \"SIMULADO\" : \"REAL\")")
    CobroPagoResponse toResponse(VentaPago entity);
}
