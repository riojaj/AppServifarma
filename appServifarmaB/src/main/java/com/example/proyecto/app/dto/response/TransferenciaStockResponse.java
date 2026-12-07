package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.TransferenciaStock;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransferenciaStockResponse {

    private Integer id;
    private String codigo;
    private Integer loteId;
    private String loteNumero;
    private String productoNombre;
    private Integer ubicacionOrigenId;
    private String ubicacionOrigenCodigo;
    private String ubicacionOrigenNombre;
    private Integer ubicacionDestinoId;
    private String ubicacionDestinoCodigo;
    private String ubicacionDestinoNombre;
    private Integer cantidad;
    private TransferenciaStock.EstadoTransferencia estado;
    private String motivo;
    private String motivoAnulacion;
    private Integer usuarioSolicitaId;
    private String usuarioSolicitaNombre;
    private LocalDateTime fechaSolicitud;
    private Integer usuarioResuelveId;
    private String usuarioResuelveNombre;
    private LocalDateTime fechaResolucion;
    private Long version;
    private String advertencia;
}
