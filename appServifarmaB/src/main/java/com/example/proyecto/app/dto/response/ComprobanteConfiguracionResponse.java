package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Configuración visible del módulo de comprobantes electrónicos (RF33).
 * Solo informa si las credenciales están configuradas; nunca sus valores.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComprobanteConfiguracionResponse {

    private String proveedor;
    private String serieBoleta;
    private String serieFactura;
    private BigDecimal umbralIdentificacion;
    private BigDecimal igvPorcentaje;
    private String emisorRuc;
    private String emisorRazonSocial;
    private String emisorDireccion;
    private String emisorUbigeo;
    private String simulacionResultado;
    private String serieNotaCreditoBoleta;
    private String serieNotaCreditoFactura;
    private Integer reintentoMinutos;
    private Integer reintentoConfiguracionMinutos;
    private Integer timeoutConexionSegundos;
    private Integer timeoutLecturaSegundos;
    private Integer loteReenvio;
    private Integer estancadoMinutos;
    private Integer alertaPendienteHoras;

    private boolean certificadoConfigurado;
    private boolean certificadoClaveConfigurada;
    private boolean solUsuarioConfigurado;
    private boolean solClaveConfigurada;
    private boolean oseUsuarioConfigurado;
    private boolean oseClaveConfigurada;
}
