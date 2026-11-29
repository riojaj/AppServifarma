package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditoriaEventoResponse {

    private Long id;
    private Integer usuarioId;
    private String usuarioNombre;
    private LocalDateTime fechaHora;
    private String ip;
    private String dispositivo;
    private String modulo;
    private String accion;
    private String descripcion;
    private String valorAnterior;
    private String valorNuevo;
    private String referencia;
}
