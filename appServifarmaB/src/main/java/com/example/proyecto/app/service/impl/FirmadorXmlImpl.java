package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.response.ResultadoFirmaXml;
import com.example.proyecto.app.service.FirmadorXml;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Firma digital simulada (sin certificado) para la parte 1 de RF33.
 *
 * <p>No se genera contenido de firma falso. Si no hay certificado configurado o
 * la firma real no está implementada, el XML se conserva sin firmar y se deja
 * una advertencia explícita.</p>
 */
@Service
@Slf4j
public class FirmadorXmlImpl implements FirmadorXml {

    @Override
    public ResultadoFirmaXml firmar(String xml, String certificado, String claveCertificado) {
        if (certificado == null || certificado.isBlank()) {
            log.warn("El XML del comprobante se guardará SIN FIRMA: no hay certificado configurado (RF33).");
            return ResultadoFirmaXml.builder()
                    .xml(xml)
                    .firmado(false)
                    .advertencia("XML sin firma digital: no hay certificado configurado.")
                    .build();
        }

        log.warn("La firma digital real aún no está implementada (RF33, parte 1). "
                + "El XML se guardará SIN FIRMAR aunque exista un certificado configurado.");
        return ResultadoFirmaXml.builder()
                .xml(xml)
                .firmado(false)
                .advertencia("XML sin firma digital: la firma real se implementará en una etapa posterior.")
                .build();
    }
}
