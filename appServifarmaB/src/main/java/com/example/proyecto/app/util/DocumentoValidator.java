package com.example.proyecto.app.util;

/**
 * Validaciones de documentos de identidad usados en comprobantes electrónicos.
 */
public final class DocumentoValidator {

    private DocumentoValidator() {
    }

    /** Valida un RUC peruano de 11 dígitos incluyendo el dígito verificador. */
    public static boolean esRucValido(String ruc) {
        if (ruc == null || !ruc.matches("\\d{11}")) {
            return false;
        }
        int[] pesos = {5, 4, 3, 2, 7, 6, 5, 4, 3, 2};
        int suma = 0;
        for (int i = 0; i < 10; i++) {
            suma += Character.getNumericValue(ruc.charAt(i)) * pesos[i];
        }
        int resto = suma % 11;
        int digito = 11 - resto;
        if (digito == 10) {
            digito = 0;
        } else if (digito == 11) {
            digito = 1;
        }
        return digito == Character.getNumericValue(ruc.charAt(10));
    }

    /** Valida un DNI peruano de 8 dígitos. */
    public static boolean esDniValido(String dni) {
        return dni != null && dni.matches("\\d{8}");
    }

    /** Valida un pasaporte o documento equivalente (mínimo 6 caracteres alfanuméricos). */
    public static boolean esPasaporteValido(String pasaporte) {
        return pasaporte != null && pasaporte.matches("[A-Za-z0-9]{6,20}");
    }
}
