package com.example.proyecto.app.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReenviarComprobanteRequest {

    /** Debe ser true: el reenvío manual es una acción confirmada por el usuario. */
    private Boolean confirmado;

    private String motivo;
}
