package com.example.proyecto.app.util;

import java.util.regex.Pattern;

/**
 * Sanea textos de error antes de persistirlos o mostrarlos, eliminando
 * credenciales y URLs con usuario:contraseña (RF40).
 */
public final class SaneadorErrores {

    private static final Pattern CREDENCIALES = Pattern.compile(
            "(?i)(password|contrasena|contraseña|passwd|pwd|pass)\\s*[=:]\\s*[^\\s,;]+");
    private static final Pattern URL_CON_USERINFO = Pattern.compile(
            "([a-zA-Z][a-zA-Z0-9+.-]*://)[^\\s/@]+@");
    private static final int LONGITUD_MAXIMA = 1000;
    private static final int PROFUNDIDAD_MAXIMA_CAUSAS = 5;

    private SaneadorErrores() {
    }

    public static String sanear(String texto) {
        if (texto == null) {
            return null;
        }
        String saneado = CREDENCIALES.matcher(texto).replaceAll("$1=***");
        saneado = URL_CON_USERINFO.matcher(saneado).replaceAll("$1***@");
        return saneado.length() > LONGITUD_MAXIMA
                ? saneado.substring(0, LONGITUD_MAXIMA)
                : saneado;
    }

    public static String sanear(Throwable error) {
        if (error == null) {
            return "Error desconocido";
        }
        StringBuilder mensaje = new StringBuilder(error.getClass().getSimpleName());
        String detalle = error.getMessage();
        if (detalle != null && !detalle.isBlank()) {
            mensaje.append(": ").append(detalle);
        }
        Throwable causa = error.getCause();
        int profundidad = 0;
        while (causa != null && causa != error && profundidad < PROFUNDIDAD_MAXIMA_CAUSAS) {
            mensaje.append(" | Causa: ").append(causa.getClass().getSimpleName());
            if (causa.getMessage() != null && !causa.getMessage().isBlank()) {
                mensaje.append(": ").append(causa.getMessage());
            }
            causa = causa.getCause();
            profundidad++;
        }
        return sanear(mensaje.toString());
    }
}
