package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.ComprobanteElectronico;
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
public class ComprobanteResponse {

    private Long id;
    private Integer ventaId;
    private ComprobanteElectronico.TipoComprobante tipo;
    private String tipoCodigo;
    private String serie;
    private Long correlativo;
    private String numeroCompleto;
    private LocalDateTime fechaEmision;
    private String moneda;

    private String emisorRuc;
    private String emisorRazonSocial;
    private String emisorDireccion;
    private String emisorUbigeo;

    private String clienteTipoDocumento;
    private String clienteNumeroDocumento;
    private String clienteNombre;
    private String clienteDireccion;

    private BigDecimal opGravada;
    private BigDecimal opExonerada;
    private BigDecimal opInafecta;
    private BigDecimal igv;
    private BigDecimal total;
    private BigDecimal vuelto;

    private String formaPago;
    private String desglosePagos;

    private ComprobanteElectronico.EstadoComprobante estado;
    private ComprobanteElectronico.EstadoEnvio estadoEnvio;
    private Integer intentos;
    private LocalDateTime proximoIntento;
    private String codigoRespuesta;
    private String mensajeRespuesta;
    private String hashXml;

    private String proveedor;
    private String usuarioEmisor;
    private Boolean esElectronico;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaEnvio;
    private LocalDateTime fechaAceptacion;

    private Long comprobanteReferenciaId;
    private String comprobanteReferenciaNumero;
    private String motivoNota;
    private Integer notaCreditoId;
    private String notaCreditoNumero;
    private Boolean rechazoDatosCliente;

    private List<ComprobanteDetalleResponse> detalles;
    private List<ComprobanteIntentoResponse> historialIntentos;
}
