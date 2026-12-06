package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.ComprobanteConfiguracionRequest;
import com.example.proyecto.app.dto.response.ComprobanteConfiguracionResponse;
import com.example.proyecto.app.dto.response.ResultadoPruebaConexionComprobante;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.ParametroSistema;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.repository.ParametroSistemaRepository;
import com.example.proyecto.app.repository.SerieComprobanteRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ComprobanteConfiguracionService;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.service.ProveedorComprobanteService;
import com.example.proyecto.app.util.CredencialCifrador;
import com.example.proyecto.app.util.DocumentoValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Configuración del módulo de comprobantes (RF33).
 *
 * <p>Las credenciales se guardan cifradas con {@link CredencialCifrador} y nunca
 * se devuelven por la API; solo se informa si están configuradas.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class ComprobanteConfiguracionServiceImpl implements ComprobanteConfiguracionService {

    private static final Map<String, String> DESCRIPCIONES = Map.ofEntries(
            Map.entry("comprobante_proveedor", "Proveedor de comprobantes electrónicos (SIMULADO)"),
            Map.entry("comprobante_serie_boleta", "Serie de boletas electrónicas"),
            Map.entry("comprobante_serie_factura", "Serie de facturas electrónicas"),
            Map.entry("comprobante_serie_nota_credito_boleta", "Serie de notas de crédito de boletas"),
            Map.entry("comprobante_serie_nota_credito_factura", "Serie de notas de crédito de facturas"),
            Map.entry("comprobante_reintento_minutos", "Minutos entre reintentos por falla de conexión"),
            Map.entry("comprobante_reintento_configuracion_minutos", "Minutos entre reintentos por configuración/autenticación"),
            Map.entry("comprobante_timeout_conexion_segundos", "Timeout de conexión con el proveedor"),
            Map.entry("comprobante_timeout_lectura_segundos", "Timeout de lectura con el proveedor"),
            Map.entry("comprobante_lote_reenvio", "Cantidad máxima de comprobantes por lote de reenvío"),
            Map.entry("comprobante_estancado_minutos", "Minutos para recuperar comprobantes atascados en ENVIANDO"),
            Map.entry("comprobante_alerta_pendiente_horas", "Horas para alertar comprobantes pendientes"),
            Map.entry("comprobante_umbral_identificacion", "Monto desde el cual se exige documento al cliente"),
            Map.entry("igv_porcentaje", "Porcentaje de IGV aplicado a los comprobantes"),
            Map.entry("comprobante_emisor_ruc", "RUC del emisor de los comprobantes"),
            Map.entry("comprobante_emisor_razon_social", "Razón social del emisor"),
            Map.entry("comprobante_emisor_direccion", "Dirección fiscal del emisor"),
            Map.entry("comprobante_ubigeo", "Ubigeo del emisor"),
            Map.entry("comprobante_simulacion_resultado", "Resultado del proveedor simulado (ACEPTAR/RECHAZAR/SIN_CONEXION)"),
            Map.entry("comprobante_certificado", "Certificado digital (cifrado)"),
            Map.entry("comprobante_certificado_clave", "Clave del certificado digital (cifrada)"),
            Map.entry("comprobante_sol_usuario", "Usuario SOL (cifrado)"),
            Map.entry("comprobante_sol_clave", "Clave SOL (cifrada)"),
            Map.entry("comprobante_ose_usuario", "Usuario OSE/PSE (cifrado)"),
            Map.entry("comprobante_ose_clave", "Clave OSE/PSE (cifrada)"));

    private final ParametroSistemaRepository parametroRepository;
    private final ParametroSistemaService parametroSistemaService;
    private final SerieComprobanteRepository serieRepository;
    private final CredencialCifrador credencialCifrador;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final ProveedorComprobanteService proveedorComprobanteService;

    @Override
    public ComprobanteConfiguracionResponse obtenerConfiguracion() {
        ComprobanteConfiguracionResponse response = ComprobanteConfiguracionResponse.builder()
                .proveedor(texto("comprobante_proveedor", "SIMULADO"))
                .serieBoleta(texto("comprobante_serie_boleta", "B001"))
                .serieFactura(texto("comprobante_serie_factura", "F001"))
                .serieNotaCreditoBoleta(texto("comprobante_serie_nota_credito_boleta", "BC01"))
                .serieNotaCreditoFactura(texto("comprobante_serie_nota_credito_factura", "FC01"))
                .reintentoMinutos(entero("comprobante_reintento_minutos", 5))
                .reintentoConfiguracionMinutos(entero("comprobante_reintento_configuracion_minutos", 30))
                .timeoutConexionSegundos(entero("comprobante_timeout_conexion_segundos", 5))
                .timeoutLecturaSegundos(entero("comprobante_timeout_lectura_segundos", 10))
                .loteReenvio(entero("comprobante_lote_reenvio", 20))
                .estancadoMinutos(entero("comprobante_estancado_minutos", 10))
                .alertaPendienteHoras(entero("comprobante_alerta_pendiente_horas", 24))
                .umbralIdentificacion(decimal("comprobante_umbral_identificacion", new BigDecimal("700.00")))
                .igvPorcentaje(decimal("igv_porcentaje", new BigDecimal("18")))
                .emisorRuc(texto("comprobante_emisor_ruc", "10474101156"))
                .emisorRazonSocial(texto("comprobante_emisor_razon_social", "ServiFarma"))
                .emisorDireccion(texto("comprobante_emisor_direccion", "Av. sinchi roca, Abancay - Apurimac"))
                .emisorUbigeo(texto("comprobante_ubigeo", ""))
                .simulacionResultado(texto("comprobante_simulacion_resultado", "ACEPTAR"))
                .build();
        response.setCertificadoConfigurado(configurado("comprobante_certificado"));
        response.setCertificadoClaveConfigurada(configurado("comprobante_certificado_clave"));
        response.setSolUsuarioConfigurado(configurado("comprobante_sol_usuario"));
        response.setSolClaveConfigurada(configurado("comprobante_sol_clave"));
        response.setOseUsuarioConfigurado(configurado("comprobante_ose_usuario"));
        response.setOseClaveConfigurada(configurado("comprobante_ose_clave"));
        return response;
    }

    @Override
    @Transactional
    public ComprobanteConfiguracionResponse actualizarConfiguracion(ComprobanteConfiguracionRequest request) {
        if (request == null) {
            throw new ParametroInvalidoException("La configuración del comprobante es obligatoria.");
        }

        Map<String, String> cambios = new LinkedHashMap<>();

        if (request.getProveedor() != null) {
            String proveedor = request.getProveedor().trim().toUpperCase();
            if (!"SIMULADO".equals(proveedor)) {
                throw new ParametroInvalidoException(
                        "En esta etapa el único proveedor soportado es SIMULADO.");
            }
            cambios.put("comprobante_proveedor", proveedor);
        }
        if (request.getSerieBoleta() != null) {
            cambios.put("comprobante_serie_boleta", validarSerie(request.getSerieBoleta(), "boleta"));
        }
        if (request.getSerieFactura() != null) {
            cambios.put("comprobante_serie_factura", validarSerie(request.getSerieFactura(), "factura"));
        }
        if (request.getSerieNotaCreditoBoleta() != null) {
            cambios.put("comprobante_serie_nota_credito_boleta",
                    validarSerie(request.getSerieNotaCreditoBoleta(), "nota de crédito de boleta"));
        }
        if (request.getSerieNotaCreditoFactura() != null) {
            cambios.put("comprobante_serie_nota_credito_factura",
                    validarSerie(request.getSerieNotaCreditoFactura(), "nota de crédito de factura"));
        }
        if (request.getReintentoMinutos() != null) {
            cambios.put("comprobante_reintento_minutos",
                    enteroPositivo(request.getReintentoMinutos(), 1, 1440, "reintento").toString());
        }
        if (request.getReintentoConfiguracionMinutos() != null) {
            cambios.put("comprobante_reintento_configuracion_minutos",
                    enteroPositivo(request.getReintentoConfiguracionMinutos(), 1, 1440,
                            "reintento de configuración").toString());
        }
        if (request.getTimeoutConexionSegundos() != null) {
            cambios.put("comprobante_timeout_conexion_segundos",
                    enteroPositivo(request.getTimeoutConexionSegundos(), 1, 120, "timeout de conexión").toString());
        }
        if (request.getTimeoutLecturaSegundos() != null) {
            cambios.put("comprobante_timeout_lectura_segundos",
                    enteroPositivo(request.getTimeoutLecturaSegundos(), 1, 300, "timeout de lectura").toString());
        }
        if (request.getLoteReenvio() != null) {
            cambios.put("comprobante_lote_reenvio",
                    enteroPositivo(request.getLoteReenvio(), 1, 200, "lote de reenvío").toString());
        }
        if (request.getEstancadoMinutos() != null) {
            cambios.put("comprobante_estancado_minutos",
                    enteroPositivo(request.getEstancadoMinutos(), 1, 1440, "minutos de estancado").toString());
        }
        if (request.getAlertaPendienteHoras() != null) {
            cambios.put("comprobante_alerta_pendiente_horas",
                    enteroPositivo(request.getAlertaPendienteHoras(), 1, 720, "alerta de pendientes").toString());
        }
        if (request.getUmbralIdentificacion() != null) {
            if (request.getUmbralIdentificacion().compareTo(BigDecimal.ZERO) < 0) {
                throw new ParametroInvalidoException("El umbral de identificación no puede ser negativo.");
            }
            cambios.put("comprobante_umbral_identificacion",
                    request.getUmbralIdentificacion().setScale(2, RoundingMode.HALF_UP).toPlainString());
        }
        if (request.getIgvPorcentaje() != null) {
            if (request.getIgvPorcentaje().compareTo(BigDecimal.ZERO) <= 0
                    || request.getIgvPorcentaje().compareTo(new BigDecimal("100")) >= 0) {
                throw new ParametroInvalidoException("El porcentaje de IGV debe estar entre 0 y 100.");
            }
            cambios.put("igv_porcentaje", request.getIgvPorcentaje().stripTrailingZeros().toPlainString());
        }
        if (request.getEmisorRuc() != null) {
            String ruc = request.getEmisorRuc().trim();
            if (!DocumentoValidator.esRucValido(ruc)) {
                throw new ParametroInvalidoException("El RUC del emisor no es válido: " + ruc);
            }
            cambios.put("comprobante_emisor_ruc", ruc);
        }
        if (request.getEmisorRazonSocial() != null) {
            cambios.put("comprobante_emisor_razon_social", requerido(request.getEmisorRazonSocial(),
                    "La razón social del emisor es obligatoria."));
        }
        if (request.getEmisorDireccion() != null) {
            cambios.put("comprobante_emisor_direccion", requerido(request.getEmisorDireccion(),
                    "La dirección del emisor es obligatoria."));
        }
        if (request.getEmisorUbigeo() != null) {
            String ubigeo = request.getEmisorUbigeo().trim();
            if (!ubigeo.isEmpty() && !ubigeo.matches("\\d{6}")) {
                throw new ParametroInvalidoException("El ubigeo debe tener 6 dígitos.");
            }
            cambios.put("comprobante_ubigeo", ubigeo);
        }
        if (request.getSimulacionResultado() != null) {
            String resultado = request.getSimulacionResultado().trim().toUpperCase();
            if (!resultado.equals("ACEPTAR") && !resultado.equals("RECHAZAR")
                    && !resultado.equals("RECHAZAR_CLIENTE") && !resultado.equals("SIN_CONEXION")
                    && !resultado.equals("ERROR_AUTENTICACION") && !resultado.equals("ERROR_CONFIGURACION")) {
                throw new ParametroInvalidoException(
                        "El resultado simulado debe ser ACEPTAR, RECHAZAR, RECHAZAR_CLIENTE, "
                                + "SIN_CONEXION, ERROR_AUTENTICACION o ERROR_CONFIGURACION.");
            }
            cambios.put("comprobante_simulacion_resultado", resultado);
        }

        cambios.forEach(this::guardarParametro);

        boolean credencialesActualizadas = false;
        credencialesActualizadas |= aplicarCredencial("comprobante_certificado", request.getCertificado());
        credencialesActualizadas |= aplicarCredencial("comprobante_certificado_clave", request.getCertificadoClave());
        credencialesActualizadas |= aplicarCredencial("comprobante_sol_usuario", request.getSolUsuario());
        credencialesActualizadas |= aplicarCredencial("comprobante_sol_clave", request.getSolClave());
        credencialesActualizadas |= aplicarCredencial("comprobante_ose_usuario", request.getOseUsuario());
        credencialesActualizadas |= aplicarCredencial("comprobante_ose_clave", request.getOseClave());

        // Asegura que las series configuradas existan para emitir el primer comprobante.
        serieRepository.insertarSiNoExiste("BOLETA", texto("comprobante_serie_boleta", "B001"));
        serieRepository.insertarSiNoExiste("FACTURA", texto("comprobante_serie_factura", "F001"));
        serieRepository.insertarSiNoExiste("NOTA_CREDITO",
                texto("comprobante_serie_nota_credito_boleta", "BC01"));
        serieRepository.insertarSiNoExiste("NOTA_CREDITO",
                texto("comprobante_serie_nota_credito_factura", "FC01"));

        auditar(cambios.keySet().stream().toList(), credencialesActualizadas);

        return obtenerConfiguracion();
    }

    @Override
    @Transactional
    public ResultadoPruebaConexionComprobante probarConexion() {
        ResultadoPruebaConexionComprobante resultado = proveedorComprobanteService.probarConexion();
        try {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.COMPROBANTE_PRUEBA_CONEXION, "COMPROBANTES",
                    "Prueba de conexión con el proveedor " + resultado.getProveedor()
                            + ": " + (resultado.isExitoso() ? "exitosa" : "fallida"),
                    null, truncar(resultado.getMensaje(), 500), "COMPROBANTE_CONFIGURACION");
        } catch (RuntimeException e) {
            log.error("No se pudo auditar la prueba de conexión de comprobantes: {}", e.getMessage());
        }
        return resultado;
    }

    private Integer entero(String clave, int defecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        if (valor == null || valor.isBlank()) {
            return defecto;
        }
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            return defecto;
        }
    }

    private Integer enteroPositivo(Integer valor, int minimo, int maximo, String etiqueta) {
        if (valor < minimo || valor > maximo) {
            throw new ParametroInvalidoException(
                    "El valor de " + etiqueta + " debe estar entre " + minimo + " y " + maximo + ".");
        }
        return valor;
    }

    private String truncar(String valor, int maximo) {
        if (valor == null) {
            return null;
        }
        return valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }

    private boolean aplicarCredencial(String clave, String valor) {
        if (valor == null) {
            return false;
        }
        String almacenar = valor.isBlank() ? "" : credencialCifrador.cifrar(valor.trim());
        guardarParametro(clave, almacenar);
        return true;
    }

    private void guardarParametro(String clave, String valor) {
        if (parametroRepository.existsByClave(clave)) {
            parametroSistemaService.actualizarValorPorClave(clave, valor);
            return;
        }
        ParametroSistema parametro = ParametroSistema.builder()
                .clave(clave)
                .valor(valor)
                .descripcion(DESCRIPCIONES.get(clave))
                .build();
        parametroRepository.save(parametro);
    }

    private void auditar(java.util.List<String> claves, boolean credencialesActualizadas) {
        try {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.COMPROBANTE_CONFIGURACION_ACTUALIZADA, "COMPROBANTES",
                    "Configuración de comprobantes actualizada: " + String.join(", ", claves),
                    null, "claves=" + String.join(",", claves), "COMPROBANTE_CONFIGURACION");
            if (credencialesActualizadas) {
                auditoriaRegistroService.registrar(
                        AuditoriaEvento.Accion.COMPROBANTE_CREDENCIAL_ACTUALIZADA, "COMPROBANTES",
                        "Credenciales de comprobantes actualizadas (valores no registrados en auditoría)",
                        null, "credenciales=actualizadas", "COMPROBANTE_CREDENCIALES");
            }
        } catch (RuntimeException e) {
            log.error("No se pudo auditar la configuración de comprobantes: {}", e.getMessage());
        }
    }

    private String validarSerie(String valor, String etiqueta) {
        String serie = requerido(valor, "La serie de " + etiqueta + " es obligatoria.").toUpperCase();
        if (!serie.matches("[A-Z0-9]{1,10}")) {
            throw new ParametroInvalidoException(
                    "La serie de " + etiqueta + " solo admite letras y números (máx. 10).");
        }
        return serie;
    }

    private String requerido(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new ParametroInvalidoException(mensaje);
        }
        return valor.trim();
    }

    private String texto(String clave, String defecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        return valor == null || valor.isBlank() ? defecto : valor;
    }

    private BigDecimal decimal(String clave, BigDecimal defecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        if (valor == null || valor.isBlank()) {
            return defecto;
        }
        try {
            return new BigDecimal(valor.trim());
        } catch (NumberFormatException e) {
            return defecto;
        }
    }

    private boolean configurado(String clave) {
        return parametroRepository.findValorByClave(clave)
                .map(valor -> !valor.isBlank())
                .orElse(false);
    }
}
