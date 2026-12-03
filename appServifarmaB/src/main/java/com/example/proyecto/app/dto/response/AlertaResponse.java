package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.Alerta;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertaResponse {

    private Integer id;
    private Alerta.TipoAlerta tipo;
    private Alerta.Severidad severidad;
    private Alerta.EstadoAlerta estado;
    private String titulo;
    private String mensaje;
    private Integer referencia;
    private Integer umbral;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaLectura;
    private LocalDateTime fechaResolucion;
    private String resueltoPor;
}
