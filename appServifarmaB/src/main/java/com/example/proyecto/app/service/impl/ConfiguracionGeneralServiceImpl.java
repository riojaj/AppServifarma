package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.ConfiguracionGeneralRequest;
import com.example.proyecto.app.dto.response.ConfiguracionGeneralResponse;
import com.example.proyecto.app.entity.ParametroSistema;
import com.example.proyecto.app.repository.ParametroSistemaRepository;
import com.example.proyecto.app.service.ConfiguracionGeneralService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Lee y actualiza los parámetros generales de la empresa en
 * {@code parametros_sistema}. Se mantienen sincronizadas las claves usadas
 * por reportes ({@code RAZON_SOCIAL}, {@code RUC_EMPRESA}, {@code IGV}, etc.)
 * y por los comprobantes electrónicos ({@code comprobante_emisor_*},
 * {@code igv_porcentaje}).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConfiguracionGeneralServiceImpl implements ConfiguracionGeneralService {

    private static final String K_RAZON_SOCIAL = "RAZON_SOCIAL";
    private static final String K_RUC = "RUC_EMPRESA";
    private static final String K_MONEDA = "MONEDA";
    private static final String K_IGV = "IGV";
    private static final String K_IMPRESORA = "IMPRESORA_TICKET";
    private static final String K_DIAS_DEVOLUCION = "dias_limite_devolucion";

    private static final String K_COMPROBANTE_RAZON_SOCIAL = "comprobante_emisor_razon_social";
    private static final String K_COMPROBANTE_RUC = "comprobante_emisor_ruc";
    private static final String K_COMPROBANTE_DIRECCION = "comprobante_emisor_direccion";
    private static final String K_COMPROBANTE_IGV = "igv_porcentaje";

    private final ParametroSistemaRepository parametroRepository;

    @Override
    public ConfiguracionGeneralResponse obtener() {
        return ConfiguracionGeneralResponse.builder()
                .razonSocial(texto(K_RAZON_SOCIAL, texto(K_COMPROBANTE_RAZON_SOCIAL, "ServiFarma")))
                .ruc(texto(K_RUC, texto(K_COMPROBANTE_RUC, "")))
                .direccionFiscal(texto(K_COMPROBANTE_DIRECCION, ""))
                .moneda(texto(K_MONEDA, "PEN"))
                .igv(entero(K_IGV, entero(K_COMPROBANTE_IGV, 18)))
                .impresoraTicket(texto(K_IMPRESORA, "POS-80"))
                .diasLimiteDevolucion(entero(K_DIAS_DEVOLUCION, 7))
                .build();
    }

    @Override
    @Transactional
    public ConfiguracionGeneralResponse actualizar(ConfiguracionGeneralRequest request) {
        String razonSocial = request.getRazonSocial().trim();
        String ruc = request.getRuc().trim();
        String direccion = request.getDireccionFiscal().trim();
        String moneda = request.getMoneda().trim().toUpperCase();
        String igv = String.valueOf(request.getIgv());
        String impresora = request.getImpresoraTicket().trim();
        String diasDevolucion = String.valueOf(request.getDiasLimiteDevolucion());

        guardar(K_RAZON_SOCIAL, razonSocial, "Nombre comercial de la empresa");
        guardar(K_COMPROBANTE_RAZON_SOCIAL, razonSocial, "Razón social del emisor de comprobantes");
        guardar(K_RUC, ruc, "RUC oficial de la botica");
        guardar(K_COMPROBANTE_RUC, ruc, "RUC del emisor de comprobantes");
        guardar(K_COMPROBANTE_DIRECCION, direccion, "Dirección fiscal del emisor");
        guardar(K_MONEDA, moneda, "Símbolo o código de la moneda oficial");
        guardar(K_IGV, igv, "Porcentaje de Impuesto General a las Ventas");
        guardar(K_COMPROBANTE_IGV, igv, "Porcentaje de IGV aplicado a los comprobantes");
        guardar(K_IMPRESORA, impresora, "Nombre de la impresora térmica predeterminada");
        guardar(K_DIAS_DEVOLUCION, diasDevolucion, "Plazo máximo en días para aceptar devoluciones");

        return obtener();
    }

    private void guardar(String clave, String valor, String descripcion) {
        ParametroSistema parametro = parametroRepository.findByClave(clave)
                .orElseGet(() -> ParametroSistema.builder()
                        .clave(clave)
                        .descripcion(descripcion)
                        .build());
        parametro.setValor(valor);
        if (parametro.getDescripcion() == null || parametro.getDescripcion().isBlank()) {
            parametro.setDescripcion(descripcion);
        }
        parametroRepository.save(parametro);
    }

    private String texto(String clave, String porDefecto) {
        return parametroRepository.findValorByClave(clave)
                .map(String::trim)
                .filter(valor -> !valor.isEmpty())
                .orElse(porDefecto);
    }

    private Integer entero(String clave, Integer porDefecto) {
        Optional<String> valor = parametroRepository.findValorByClave(clave);
        if (valor.isEmpty() || valor.get().isBlank()) {
            return porDefecto;
        }
        try {
            return Integer.parseInt(valor.get().trim());
        } catch (NumberFormatException ex) {
            return porDefecto;
        }
    }
}
