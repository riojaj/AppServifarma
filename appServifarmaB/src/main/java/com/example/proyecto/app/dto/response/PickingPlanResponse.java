package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PickingPlanResponse {

    private Integer productoId;
    private String productoNombre;
    private Integer cantidadSolicitada;
    private Integer cantidadDisponible;
    private Boolean suficiente;
    private List<PickingLineaResponse> lineas;
}
