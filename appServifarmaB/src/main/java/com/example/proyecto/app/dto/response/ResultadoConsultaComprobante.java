package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.ComprobanteElectronico;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Resultado de consultar el estado de un comprobante en el proveedor.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResultadoConsultaComprobante {

    private ComprobanteElectronico.EstadoComprobante estado;
    private ComprobanteElectronico.EstadoEnvio estadoEnvio;
    private String codigoRespuesta;
    private String mensaje;
    private byte[] cdrContenido;
    private String cdrNombre;
}
