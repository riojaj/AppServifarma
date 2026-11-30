package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.dto.response.ReposicionSugeridaResponse.ProveedorOpcion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReposicionPaginaResponse {
    private List<ReposicionSugeridaResponse> contenido;
    private long totalRegistros;
    private int pagina;
    private int tamano;
    private int totalPaginas;
    private long pendientes;
    private long aprobadas;
    private long convertidas;
    private List<ProveedorOpcion> proveedores;
}

