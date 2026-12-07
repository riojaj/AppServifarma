package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.Ubicacion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PickingLineaResponse {

    private Integer productoId;
    private String productoNombre;
    private Integer loteId;
    private String loteNumero;
    private LocalDate fechaVencimiento;
    private Integer ubicacionId;
    private String ubicacionCodigo;
    private String ubicacionNombre;
    private Ubicacion.TipoUbicacion ubicacionTipo;
    private Integer cantidad;
}
