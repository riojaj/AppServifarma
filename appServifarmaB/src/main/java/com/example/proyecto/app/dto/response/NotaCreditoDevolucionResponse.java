package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotaCreditoDevolucionResponse {

    private Integer id;
    private String numero;
    private BigDecimal monto;
    private LocalDateTime fecha;
    private String estado;
    private Boolean pendienteEmisionElectronica;
}
