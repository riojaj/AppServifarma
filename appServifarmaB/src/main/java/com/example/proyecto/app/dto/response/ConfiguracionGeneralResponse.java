package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Datos generales de la empresa expuestos al administrador.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfiguracionGeneralResponse {

    private String razonSocial;
    private String ruc;
    private String direccionFiscal;
    private String moneda;
    private Integer igv;
    private String impresoraTicket;
    private Integer diasLimiteDevolucion;
}
