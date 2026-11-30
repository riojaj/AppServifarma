package com.example.proyecto.app.util;

import com.example.proyecto.app.entity.ParametroSistema;
import com.example.proyecto.app.repository.ParametroSistemaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Proporciona el umbral de meses de vigencia de un lote (RF31).
 * El valor vive en la tabla parametros_sistema para que el negocio pueda
 * cambiarlo sin tocar código; si la clave todavía no existe se crea con un
 * insert idempotente (6 meses por defecto).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UmbralVencimientoProvider {

    public static final String CLAVE = "meses_minimos_vencimiento_lote";
    public static final int VALOR_DEFECTO = 6;

    private final ParametroSistemaRepository parametroRepository;

    /** Meses mínimos de vigencia exigidos antes de recibir un lote. */
    public int obtenerMeses() {
        Optional<String> valor = parametroRepository.findValorByClave(CLAVE);
        if (valor.isPresent()) {
            return parsear(valor.get());
        }
        // Insert idempotente: otro hilo/proceso pudo crearlo entre comprobaciones.
        if (!parametroRepository.existsByClave(CLAVE)) {
            parametroRepository.save(ParametroSistema.builder()
                    .clave(CLAVE)
                    .valor(String.valueOf(VALOR_DEFECTO))
                    .descripcion("Meses minimos de vigencia de un lote antes de su vencimiento (RF31)")
                    .build());
            log.info("Parámetro {} creado con valor por defecto ({} meses)", CLAVE, VALOR_DEFECTO);
            return VALOR_DEFECTO;
        }
        return parametroRepository.findValorByClave(CLAVE).map(this::parsear).orElse(VALOR_DEFECTO);
    }

    private int parsear(String valor) {
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            log.warn("Parámetro {} con valor no numérico '{}'; se usa {}", CLAVE, valor, VALOR_DEFECTO);
            return VALOR_DEFECTO;
        }
    }
}
