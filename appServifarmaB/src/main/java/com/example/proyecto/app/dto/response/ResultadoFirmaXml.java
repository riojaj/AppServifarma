package com.example.proyecto.app.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Resultado del intento de firma digital del XML (RF33).
 * La firma real queda pendiente de un certificado y una implementación válida.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResultadoFirmaXml {

    private String xml;
    private boolean firmado;
    private String advertencia;
}
