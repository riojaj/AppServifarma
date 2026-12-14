package com.example.proyecto.app.service;

/**
 * Genera y valida los códigos de 6 dígitos usados como segunda verificación
 * antes de guardar las configuraciones dinámicas.
 */
public interface VerificationCodeService {

    /**
     * Genera un código de 6 dígitos, lo asocia al usuario y lo envía por correo.
     *
     * @return correo destino enmascarado (ej. "ad****@dominio.com")
     */
    String generarYEnviar(String usuario, String correoDestino);

    /**
     * Valida el código y, si es correcto, lo consume (no puede reutilizarse).
     */
    void validarYConsumir(String usuario, String codigo);
}
