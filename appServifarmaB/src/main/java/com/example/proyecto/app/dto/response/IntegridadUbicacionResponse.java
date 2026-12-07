package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegridadUbicacionResponse {

    private Integer loteId;
    private String loteNumero;
    private String productoNombre;
    private Integer stockTotal;
    private Integer sumaUbicaciones;
    private Integer diferencia;
}
