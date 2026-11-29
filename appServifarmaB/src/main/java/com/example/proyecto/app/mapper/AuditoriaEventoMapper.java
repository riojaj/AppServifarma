package com.example.proyecto.app.mapper;

import com.example.proyecto.app.config.MapStructConfig;
import com.example.proyecto.app.dto.response.AuditoriaEventoResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(config = MapStructConfig.class)
public interface AuditoriaEventoMapper {

    AuditoriaEventoResponse toResponse(AuditoriaEvento entity);

    List<AuditoriaEventoResponse> toResponseList(List<AuditoriaEvento> entities);
}
