package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Página de correos de la cola con filtros (RF40).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorreoPaginaResponse {

    private List<CorreoColaResponse> contenido;
    private long totalRegistros;
    private int pagina;
    private int tamano;
    private int totalPaginas;
}
