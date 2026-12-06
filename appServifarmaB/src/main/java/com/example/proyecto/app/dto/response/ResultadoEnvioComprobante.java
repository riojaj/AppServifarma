package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.entity.ComprobanteIntento;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Resultado de un intento de envío al proveedor de comprobantes.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResultadoEnvioComprobante {

    private ComprobanteElectronico.EstadoComprobante estado;
    private boolean sinConexion;
    private String codigoRespuesta;
    private String mensaje;
    private byte[] cdrContenido;
    private String cdrNombre;
    private ComprobanteIntento.TipoError tipoError;
    private boolean rechazoDatosCliente;
}
