package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.Ubicacion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UbicacionResponse {

    private Integer id;
    private String codigo;
    private String nombre;
    private Ubicacion.TipoUbicacion tipo;
    private String descripcion;
    private Boolean activa;
    private Boolean esDefecto;
    private LocalDateTime fechaCreacion;
    private Integer saldoTotal;
}
