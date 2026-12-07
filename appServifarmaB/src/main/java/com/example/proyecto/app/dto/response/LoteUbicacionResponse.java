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
public class LoteUbicacionResponse {

    private Integer id;
    private Integer loteId;
    private String loteNumero;
    private Integer ubicacionId;
    private String ubicacionCodigo;
    private String ubicacionNombre;
    private Ubicacion.TipoUbicacion ubicacionTipo;
    private Integer cantidad;
}
