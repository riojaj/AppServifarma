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
public class TrasladoUbicacionResponse {

    private Integer id;
    private Integer loteId;
    private String loteNumero;
    private String productoNombre;
    private Integer origenId;
    private String origenCodigo;
    private String origenNombre;
    private Integer destinoId;
    private String destinoCodigo;
    private String destinoNombre;
    private Integer cantidad;
    private Integer usuarioId;
    private String usuarioNombre;
    private LocalDateTime fecha;
    private String motivo;
    private Integer transferenciaId;
}
