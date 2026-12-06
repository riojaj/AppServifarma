package com.example.proyecto.app.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Conversión de importes a letras para el XML y la representación impresa (RF33).
 */
public final class NumeroALetras {

    private static final String[] NUMEROS = {
            "CERO", "UNO", "DOS", "TRES", "CUATRO", "CINCO", "SEIS", "SIETE", "OCHO", "NUEVE",
            "DIEZ", "ONCE", "DOCE", "TRECE", "CATORCE", "QUINCE", "DIECISEIS", "DIECISIETE",
            "DIECIOCHO", "DIECINUEVE", "VEINTE", "VEINTIUNO", "VEINTIDOS", "VEINTITRES",
            "VEINTICUATRO", "VEINTICINCO", "VEINTISEIS", "VEINTISIETE", "VEINTIOCHO", "VEINTINUEVE"
    };

    private static final String[] DECENAS = {
            "", "DIEZ", "VEINTE", "TREINTA", "CUARENTA", "CINCUENTA",
            "SESENTA", "SETENTA", "OCHENTA", "NOVENTA"
    };

    private static final String[] CENTENAS = {
            "", "CIENTO", "DOSCIENTOS", "TRESCIENTOS", "CUATROCIENTOS", "QUINIENTOS",
            "SEISCIENTOS", "SETECIENTOS", "OCHOCIENTOS", "NOVECIENTOS"
    };

    private NumeroALetras() {
    }

    public static String convertir(BigDecimal monto) {
        BigDecimal valor = monto == null ? BigDecimal.ZERO : monto.setScale(2, RoundingMode.HALF_UP);
        long entero = valor.longValue();
        int centavos = valor.remainder(BigDecimal.ONE).movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP).intValue();
        String letras = convertirEntero(entero);
        if (entero == 1) {
            letras = "UN";
        }
        return "SON " + letras + " CON " + String.format("%02d", centavos) + "/100 SOLES";
    }

    private static String convertirEntero(long numero) {
        if (numero == 0) {
            return "CERO";
        }
        if (numero < 0) {
            return "MENOS " + convertirEntero(-numero);
        }
        if (numero < 30) {
            return NUMEROS[(int) numero];
        }
        if (numero < 100) {
            int decena = (int) (numero / 10);
            int unidad = (int) (numero % 10);
            return unidad == 0 ? DECENAS[decena] : DECENAS[decena] + " Y " + NUMEROS[unidad];
        }
        if (numero < 1000) {
            if (numero == 100) {
                return "CIEN";
            }
            int centena = (int) (numero / 100);
            long resto = numero % 100;
            return CENTENAS[centena] + (resto > 0 ? " " + convertirEntero(resto) : "");
        }
        if (numero < 1_000_000L) {
            long miles = numero / 1000;
            long resto = numero % 1000;
            String base = miles == 1 ? "MIL" : convertirEntero(miles) + " MIL";
            return resto > 0 ? base + " " + convertirEntero(resto) : base;
        }
        if (numero < 1_000_000_000L) {
            long millones = numero / 1_000_000L;
            long resto = numero % 1_000_000L;
            String base = millones == 1 ? "UN MILLON" : convertirEntero(millones) + " MILLONES";
            return resto > 0 ? base + " " + convertirEntero(resto) : base;
        }
        long milesMillones = numero / 1_000_000_000L;
        long resto = numero % 1_000_000_000L;
        String base = convertirEntero(milesMillones) + " MIL MILLONES";
        return resto > 0 ? base + " " + convertirEntero(resto) : base;
    }
}
