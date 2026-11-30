package com.example.proyecto.app.util;

import com.example.proyecto.app.dto.request.ParametroSistemaRequest;
import com.example.proyecto.app.service.ParametroSistemaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Umbrales configurables del reporte de rotación y permanencia (RF15).
 * Si una clave no existe, se crea con su valor inicial usando el servicio de parámetros.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UmbralesRotacionProvider {

    public static final String CLAVE_DIAS_SIN_VENTAS_BAJA = "rf15_dias_sin_ventas_baja";
    public static final String CLAVE_CORTE_ALTA = "rf15_corte_rotacion_alta_unidades_dia";
    public static final String CLAVE_CORTE_MEDIA = "rf15_corte_rotacion_media_unidades_dia";

    public static final int DIAS_SIN_VENTAS_BAJA_DEFECTO = 90;
    public static final BigDecimal CORTE_ALTA_DEFECTO = new BigDecimal("5");
    public static final BigDecimal CORTE_MEDIA_DEFECTO = new BigDecimal("1");

    private final ParametroSistemaService parametroService;

    /** Días sin ventas a partir de los cuales la rotación se considera Baja. */
    public int obtenerDiasSinVentasBaja() {
        String valor = obtenerOCrear(CLAVE_DIAS_SIN_VENTAS_BAJA, String.valueOf(DIAS_SIN_VENTAS_BAJA_DEFECTO),
                "Dias sin ventas para clasificar la rotacion como Baja (RF15)");
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            log.warn("Parámetro {} con valor no numérico '{}'; se usa {}", CLAVE_DIAS_SIN_VENTAS_BAJA, valor,
                    DIAS_SIN_VENTAS_BAJA_DEFECTO);
            return DIAS_SIN_VENTAS_BAJA_DEFECTO;
        }
    }

    /** Unidades vendidas por día a partir de las cuales la rotación es Alta. */
    public BigDecimal obtenerCorteRotacionAlta() {
        return obtenerDecimal(CLAVE_CORTE_ALTA, CORTE_ALTA_DEFECTO,
                "Unidades vendidas por dia para rotacion Alta (RF15)");
    }

    /** Unidades vendidas por día a partir de las cuales la rotación es Media. */
    public BigDecimal obtenerCorteRotacionMedia() {
        return obtenerDecimal(CLAVE_CORTE_MEDIA, CORTE_MEDIA_DEFECTO,
                "Unidades vendidas por dia para rotacion Media (RF15)");
    }

    private BigDecimal obtenerDecimal(String clave, BigDecimal defecto, String descripcion) {
        String valor = obtenerOCrear(clave, defecto.toPlainString(), descripcion);
        try {
            return new BigDecimal(valor.trim());
        } catch (NumberFormatException e) {
            log.warn("Parámetro {} con valor no numérico '{}'; se usa {}", clave, valor, defecto);
            return defecto;
        }
    }

    private String obtenerOCrear(String clave, String valorDefecto, String descripcion) {
        String valor = parametroService.obtenerValorPorClave(clave);
        if (valor != null && !valor.isBlank()) {
            return valor;
        }
        if (!parametroService.existePorClave(clave)) {
            parametroService.crearParametro(ParametroSistemaRequest.builder()
                    .clave(clave)
                    .valor(valorDefecto)
                    .descripcion(descripcion)
                    .build());
            log.info("Parámetro {} creado con valor inicial {}", clave, valorDefecto);
        }
        valor = parametroService.obtenerValorPorClave(clave);
        return valor != null && !valor.isBlank() ? valor : valorDefecto;
    }
}
