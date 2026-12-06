package com.example.proyecto.app.dto.response;

import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.entity.ComprobanteIntento;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComprobanteIntentoResponse {

    private Long id;
    private Integer numeroIntento;
    private LocalDateTime fechaIntento;
    private ComprobanteElectronico.EstadoComprobante resultado;
    private String codigoRespuesta;
    private String mensaje;
    private ComprobanteIntento.TipoError tipoError;
    private Long duracionMs;
}
