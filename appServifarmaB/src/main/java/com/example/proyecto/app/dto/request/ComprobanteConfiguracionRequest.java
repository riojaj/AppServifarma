package com.example.proyecto.app.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Configuración de emisión electrónica (RF33).
 * Los campos secretos son solo de escritura: nunca se devuelven por la API.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComprobanteConfiguracionRequest {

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

    // Credenciales: null = no modificar; cadena vacía = limpiar.
    private String certificado;
    private String certificadoClave;
    private String solUsuario;
    private String solClave;
    private String oseUsuario;
    private String oseClave;
}
