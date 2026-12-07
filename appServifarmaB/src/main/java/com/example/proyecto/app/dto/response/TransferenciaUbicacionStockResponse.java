package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.Ubicacion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransferenciaUbicacionStockResponse {

    private Integer loteId;
    private Integer ubicacionId;
    private String ubicacionCodigo;
    private String ubicacionNombre;
    private Ubicacion.TipoUbicacion ubicacionTipo;
    private Boolean activa;
    private Integer stockDisponible;
}
