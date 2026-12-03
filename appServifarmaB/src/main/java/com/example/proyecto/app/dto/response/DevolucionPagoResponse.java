package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.Venta;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DevolucionPagoResponse {

    private Integer id;
    private Venta.MedioPago medioPago;
    private BigDecimal monto;
    private Boolean esSimulado;
}
