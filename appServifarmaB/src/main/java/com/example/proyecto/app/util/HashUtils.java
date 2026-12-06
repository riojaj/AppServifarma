package com.example.proyecto.app.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Utilidades de resumen criptográfico para el XML del comprobante (RF33).
 */
public final class HashUtils {

    private HashUtils() {
    }

    public static String sha256Hex(String contenido) {
        return sha256Hex(contenido == null ? new byte[0] : contenido.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256Hex(byte[] contenido) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(contenido == null ? new byte[0] : contenido);
            StringBuilder salida = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                salida.append(String.format("%02x", b));
            }
            return salida.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("No se pudo calcular el hash SHA-256 del XML", e);
        }
    }
}
