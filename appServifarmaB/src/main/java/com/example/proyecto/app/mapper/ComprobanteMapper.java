package com.example.proyecto.app.mapper;

import com.example.proyecto.app.config.MapStructConfig;
import com.example.proyecto.app.dto.response.ComprobanteDetalleResponse;
import com.example.proyecto.app.dto.response.ComprobanteIntentoResponse;
import com.example.proyecto.app.dto.response.ComprobanteResponse;
import com.example.proyecto.app.dto.response.ComprobanteResumenResponse;
import com.example.proyecto.app.entity.ComprobanteDetalle;
import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.entity.ComprobanteIntento;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface ComprobanteMapper {

    @Mapping(source = "venta.id", target = "ventaId")
    @Mapping(source = "comprobanteReferencia.id", target = "comprobanteReferenciaId")
    @Mapping(source = "comprobanteReferencia.numeroCompleto", target = "comprobanteReferenciaNumero")
    @Mapping(source = "notaCredito.id", target = "notaCreditoId")
    @Mapping(source = "notaCredito.numero", target = "notaCreditoNumero")
    @Mapping(target = "historialIntentos", ignore = true)
    ComprobanteResponse toResponse(ComprobanteElectronico entity);

    ComprobanteDetalleResponse toDetalleResponse(ComprobanteDetalle entity);

    ComprobanteIntentoResponse toIntentoResponse(ComprobanteIntento entity);

    @Mapping(source = "venta.id", target = "ventaId")
    ComprobanteResumenResponse toResumen(ComprobanteElectronico entity);
}
