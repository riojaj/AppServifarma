package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.ComprobanteElectronico;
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
public class ComprobanteResumenResponse {

    private Long id;
    private Integer ventaId;
    private ComprobanteElectronico.TipoComprobante tipo;
    private String tipoCodigo;
    private String serie;
    private Long correlativo;
    private String numeroCompleto;
    private String clienteNombre;
    private LocalDateTime fechaEmision;
    private BigDecimal total;
    private ComprobanteElectronico.EstadoComprobante estado;
    private ComprobanteElectronico.EstadoEnvio estadoEnvio;
    private Integer intentos;
    private LocalDateTime proximoIntento;
    private String proveedor;
}
