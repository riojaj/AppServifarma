package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.response.ResultadoFirmaXml;

/**
 * Firma digital del XML del comprobante (RF33).
 * La implementación de la parte 1 no produce una firma real: deja constancia de
 * que el XML se almacena sin firmar hasta que exista un certificado válido.
 */
public interface FirmadorXml {

    ResultadoFirmaXml firmar(String xml, String certificado, String claveCertificado);
}
