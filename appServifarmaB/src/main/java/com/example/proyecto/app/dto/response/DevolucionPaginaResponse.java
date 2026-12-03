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
public class DevolucionPaginaResponse {

    private List<DevolucionResponse> contenido;
    private long totalRegistros;
    private int pagina;
    private int tamano;
    private int totalPaginas;
}
