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
public class ConversionReposicionResponse {
    private List<OrdenCompraResponse> ordenes;
    private int sugerenciasConvertidas;
    private String mensaje;
}

