package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertasResumenResponse {

    /**
     * Conteo de alertas en estado 'nueva' por severidad (BAJA, MEDIA, ALTA, CRITICA).
     */
    private Map<String, Long> nuevaPorSeveridad;
    private long totalNuevas;
    private List<AlertaResponse> ultimas;
}
