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
public class ResultadoPruebaConexionComprobante {

    private boolean exitoso;
    private String proveedor;
    private String mensaje;
    private LocalDateTime fechaPrueba;
}
