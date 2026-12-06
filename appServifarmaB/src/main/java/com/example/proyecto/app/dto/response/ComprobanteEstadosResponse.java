package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComprobanteEstadosResponse {

    private long total;
    private long pendientes;
    private long aceptados;
    private long rechazados;
    private long enCola;
    private long enviados;
    private long sinConexion;
    private long enProceso;
    private long pendientesAntiguos;
}
