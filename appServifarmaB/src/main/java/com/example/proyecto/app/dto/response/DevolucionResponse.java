package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DevolucionResponse {

    private Integer id;
    private Integer ventaId;
    private LocalDateTime fecha;
    /** TOTAL cuando se devuelve toda la venta; PARCIAL en caso contrario. */
    private String tipo;
    private String motivo;
    private BigDecimal montoDevuelto;
    private Integer usuarioSolicitanteId;
    private String usuarioSolicitanteNombre;
    private Integer usuarioAutorizadorId;
    private String usuarioAutorizadorNombre;
    private LocalDateTime fechaAutorizacion;
    private String estado;
    private String observacion;

    private NotaCreditoDevolucionResponse notaCredito;
    private List<DevolucionDetalleResponse> detalles;
    private List<DevolucionPagoResponse> pagos;
}
