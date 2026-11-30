package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeneracionReposicionResponse {
    private LocalDate fecha;
    private int creadas;
    private int actualizadas;
    private int omitidas;
    private long totalPendientes;
}

