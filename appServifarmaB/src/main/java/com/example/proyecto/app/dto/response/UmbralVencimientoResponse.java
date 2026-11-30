package com.example.proyecto.app.dto.response;

import lombok.Data;

/**
 * Umbral de vencimiento en meses que aplica RF31:
 * por debajo de este valor el lote requiere autorización de administrador.
 */
@Data
public class UmbralVencimientoResponse {
    private int meses;
    private String mensaje;

    public UmbralVencimientoResponse() {
    }

    public UmbralVencimientoResponse(int meses, String mensaje) {
        this.meses = meses;
        this.mensaje = mensaje;
    }
}
