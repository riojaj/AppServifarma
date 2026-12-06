package com.example.proyecto.app.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Datos del cierre de caja que se publican al finalizar la transacción (RF40).
 * Se construyen dentro del cierre para no depender de la base de datos
 * después del commit.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CierreCajaEvent {

    private Integer cajaId;
    private LocalDateTime fechaApertura;
    private LocalDateTime fechaCierre;
    private String usuarioApertura;
    private String usuarioCierre;
    private BigDecimal montoApertura;
    private BigDecimal totalVentas;
    private BigDecimal totalDevoluciones;
    private BigDecimal totalVentasSimuladas;
    private BigDecimal totalEfectivoEsperado;
    private BigDecimal montoDeclarado;
    private BigDecimal diferencia;
    /** Total por medio de pago, sin incluir cobros simulados. */
    private Map<String, BigDecimal> totalesPorMedioPago;
}
