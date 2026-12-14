package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.CorreoConfiguracionRequest;
import com.example.proyecto.app.dto.response.ConfiguracionesResponse;
import com.example.proyecto.app.entity.SystemConfiguration;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.repository.SystemConfigurationRepository;
import com.example.proyecto.app.security.JwtUtil;
import com.example.proyecto.app.service.ConfiguracionService;
import com.example.proyecto.app.service.ConfigurationService;
import com.example.proyecto.app.service.SmtpConfiguracionService;
import com.example.proyecto.app.util.CredencialCifrador;
import com.example.proyecto.app.util.SecurityUtils;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConfigurationServiceImpl implements ConfigurationService {

    // ============================ CLAVES EDITABLES ============================
    public static final String K_TIEMPO_INACTIVIDAD = "tiempo_inactividad_minutos";
    public static final String K_HORAS_CIERRE = "horas_cierre_turno";
    public static final String K_INTENTOS = "intentos_fallidos_maximos";
    public static final String K_BLOQUEO = "bloqueo_minutos";
    public static final String K_SMTP_USUARIO = "spring.mail.username";
    public static final String K_SMTP_PASSWORD = "spring.mail.password";
    public static final String K_JSONPE = "jsonpe.api-key";
    public static final String K_CLOUD_NAME = "cloudinary.cloud-name";
    public static final String K_CLOUD_API_KEY = "cloudinary.api-key";
    public static final String K_CLOUD_API_SECRET = "cloudinary.api-secret";
    public static final String K_JWT_EXPIRATION = "jwt.expiration";

    private static final String PROPERTY_SOURCE_NAME = "systemConfigurationsOverrides";

    /** Lista blanca: cualquier otra clave se rechaza. */
    private static final Set<String> EDITABLES = Set.of(
            K_TIEMPO_INACTIVIDAD, K_HORAS_CIERRE, K_INTENTOS, K_BLOQUEO,
            K_SMTP_USUARIO, K_SMTP_PASSWORD, K_JSONPE,
            K_CLOUD_NAME, K_CLOUD_API_KEY, K_CLOUD_API_SECRET,
            K_JWT_EXPIRATION);

    /** Claves bloqueadas explícitamente (aunque no estén en EDITABLES). */
    private static final Set<String> BLOQUEADAS = Set.of(
            "spring.datasource.url", "spring.datasource.username", "spring.datasource.password",
            "spring.jpa.hibernate.ddl-auto", "server.port", "jwt.secret");

    /** Valores que además se sincronizan con la tabla legacy "configuracion". */
    private static final Set<String> LEGACY = Set.of(
            K_TIEMPO_INACTIVIDAD, K_HORAS_CIERRE, K_INTENTOS, K_BLOQUEO);

    /** Secretos: se cifran al guardar y se descifran al aplicar. */
    private static final Set<String> SECRETAS = Set.of(
            K_SMTP_PASSWORD, K_JSONPE, K_CLOUD_API_KEY, K_CLOUD_API_SECRET);

    private static final Map<String, String> DESCRIPCIONES = descripciones();
    private static final Pattern HORA = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

    private final SystemConfigurationRepository repository;
    private final CredencialCifrador credencialCifrador;
    private final Environment environment;
    private final JwtUtil jwtUtil;
    private final ConfiguracionService configuracionService;
    private final ObjectProvider<SmtpConfiguracionService> smtpConfiguracionProvider;
    private final SecurityUtils securityUtils;

    /** Valores tal como están almacenados (los secretos pueden venir cifrados). */
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    /** Valores efectivos expuestos a Spring Environment (secretos descifrados). */
    private final Map<String, Object> overrides = new ConcurrentHashMap<>();

    @PostConstruct
    public void cargarDesdeBaseDeDatos() {
        repository.findAll().forEach(config -> {
            if (config.getKey() != null) {
                cache.put(config.getKey(), config.getValue());
            }
        });

        cache.forEach((clave, valor) -> {
            String efectivo = valorEfectivoAlmacenado(clave, valor);
            if (efectivo != null) {
                overrides.put(clave, efectivo);
            }
        });

        if (environment instanceof ConfigurableEnvironment configurable) {
            configurable.getPropertySources()
                    .addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, overrides));
        }

        aplicarExpiracionJwt();
        log.info("Configuraciones dinámicas cargadas desde BD: {} clave(s)", cache.size());
    }

    @Override
    public String getValor(String clave) {
        String almacenado = cache.get(clave);
        if (almacenado != null) {
            return valorEfectivoAlmacenado(clave, almacenado);
        }
        String valor = environment.getProperty(clave);
        if (valor == null) {
            // Compatibilidad con claves definidas con guion bajo en application.properties
            // (p. ej. cloudinary.cloud_name frente a cloudinary.cloud-name).
            String alterna = clave.indexOf('-') >= 0
                    ? clave.replace('-', '_')
                    : clave.replace('_', '-');
            valor = environment.getProperty(alterna);
        }
        return valor;
    }

    @Override
    public String getValor(String clave, String valorDefecto) {
        String valor = getValor(clave);
        return (valor != null && !valor.isBlank()) ? valor : valorDefecto;
    }

    @Override
    public int getValorInt(String clave, int valorDefecto) {
        try {
            String valor = getValor(clave);
            return (valor != null && !valor.isBlank()) ? Integer.parseInt(valor.trim()) : valorDefecto;
        } catch (NumberFormatException ex) {
            return valorDefecto;
        }
    }

    @Override
    public long getValorLong(String clave, long valorDefecto) {
        try {
            String valor = getValor(clave);
            return (valor != null && !valor.isBlank()) ? Long.parseLong(valor.trim()) : valorDefecto;
        } catch (NumberFormatException ex) {
            return valorDefecto;
        }
    }

    @Override
    public List<String> clavesEditables() {
        return new ArrayList<>(EDITABLES);
    }

    @Override
    public ConfiguracionesResponse obtenerConfiguraciones() {
        return ConfiguracionesResponse.builder()
                .tiempoInactividadMinutos(getValor(K_TIEMPO_INACTIVIDAD, ""))
                .horasCierreTurno(getValor(K_HORAS_CIERRE, ""))
                .smtpUsuario(getValor(K_SMTP_USUARIO, ""))
                .smtpPasswordConfigurada(estaConfigurada(K_SMTP_PASSWORD))
                .jsonpeApiKeyConfigurada(estaConfigurada(K_JSONPE))
                .cloudinaryCloudName(getValor(K_CLOUD_NAME, ""))
                .cloudinaryApiKeyConfigurada(estaConfigurada(K_CLOUD_API_KEY))
                .cloudinaryApiSecretConfigurada(estaConfigurada(K_CLOUD_API_SECRET))
                .jwtExpiracion(getValorLong(K_JWT_EXPIRATION, 86_400_000L))
                .build();
    }

    @Override
    @Transactional
    public void guardarConfiguraciones(Map<String, String> valores) {
        if (valores == null || valores.isEmpty()) {
            throw new BusinessException("No se enviaron configuraciones para guardar");
        }

        validarClaves(valores.keySet());
        validarValores(valores);

        String usuario = usuarioActual();
        for (Map.Entry<String, String> entrada : valores.entrySet()) {
            String clave = entrada.getKey();
            String valor = normalizar(entrada.getValue());
            if (valor == null) {
                continue;
            }

            if (SECRETAS.contains(clave)) {
                if (valor.isBlank()) {
                    // Un secreto vacío significa "conservar el actual".
                    continue;
                }
                String cifrado = credencialCifrador.cifrar(valor);
                upsert(clave, cifrado, usuario);
                cache.put(clave, cifrado);
                overrides.put(clave, valor);
            } else {
                upsert(clave, valor, usuario);
                cache.put(clave, valor);
                overrides.put(clave, valor);
            }
        }

        aplicarExpiracionJwt();

        // Los servicios externos (tabla legacy y SMTP) se sincronizan después del
        // commit para que un fallo suyo no revierta el guardado principal.
        Map<String, String> copia = new HashMap<>(valores);
        Runnable sincronizacion = () -> {
            sincronizarSesionLegacy(copia);
            sincronizarSmtp(copia);
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sincronizacion.run();
                }
            });
        } else {
            sincronizacion.run();
        }

        log.info("Configuraciones dinámicas aplicadas por '{}': {}", usuario, valores.keySet());
    }

    // ============================ VALIDACIONES ============================
    private void validarClaves(Set<String> claves) {
        for (String clave : claves) {
            if (clave == null) {
                throw new ParametroInvalidoException("Se recibió una clave de configuración vacía");
            }
            if (BLOQUEADAS.contains(clave)) {
                throw new ParametroInvalidoException(
                        "La clave '" + clave + "' está bloqueada por seguridad y no puede modificarse");
            }
            if (!EDITABLES.contains(clave)) {
                throw new ParametroInvalidoException(
                        "La clave '" + clave + "' no está permitida. Solo se pueden editar: "
                                + String.join(", ", new java.util.TreeSet<>(EDITABLES)));
            }
        }
    }

    private void validarValores(Map<String, String> valores) {
        for (Map.Entry<String, String> entrada : valores.entrySet()) {
            String clave = entrada.getKey();
            String valor = normalizar(entrada.getValue());
            if (valor == null || (SECRETAS.contains(clave) && valor.isBlank())) {
                continue;
            }
            switch (clave) {
                case K_TIEMPO_INACTIVIDAD -> validarEnteroPositivo(clave, valor, "El tiempo de inactividad (minutos)");
                case K_INTENTOS -> validarEnteroPositivo(clave, valor, "Los intentos fallidos máximos");
                case K_BLOQUEO -> validarEnteroPositivo(clave, valor, "Los minutos de bloqueo");
                case K_HORAS_CIERRE -> validarHorasCierre(valor);
                case K_JWT_EXPIRATION -> validarJwtExpiracion(valor);
                case K_SMTP_USUARIO -> {
                    if (valor.length() > 150) {
                        throw new ParametroInvalidoException("El usuario SMTP no puede exceder 150 caracteres");
                    }
                }
                case K_CLOUD_NAME -> {
                    if (valor.length() > 100) {
                        throw new ParametroInvalidoException("El cloud-name no puede exceder 100 caracteres");
                    }
                }
                default -> { /* API keys y secretos: solo se valida que no estén vacíos */ }
            }
        }
    }

    private void validarEnteroPositivo(String clave, String valor, String etiqueta) {
        try {
            int numero = Integer.parseInt(valor);
            if (numero < 1) {
                throw new ParametroInvalidoException(etiqueta + " debe ser un entero mayor o igual a 1");
            }
        } catch (NumberFormatException ex) {
            throw new ParametroInvalidoException(etiqueta + " debe ser un número entero válido");
        }
    }

    private void validarHorasCierre(String valor) {
        String[] partes = valor.split(",");
        if (partes.length == 0) {
            throw new ParametroInvalidoException("Debe indicar al menos una hora de cierre de turno");
        }
        for (String parte : partes) {
            if (!HORA.matcher(parte.trim()).matches()) {
                throw new ParametroInvalidoException(
                        "Formato de hora inválido: '" + parte.trim() + "'. Use HH:MM separadas por coma (ej. 13:00,18:00)");
            }
        }
    }

    private void validarJwtExpiracion(String valor) {
        try {
            long ms = Long.parseLong(valor);
            if (ms <= 0) {
                throw new ParametroInvalidoException("jwt.expiration debe ser un número positivo en milisegundos");
            }
        } catch (NumberFormatException ex) {
            throw new ParametroInvalidoException("jwt.expiration debe ser un número en milisegundos");
        }
    }

    // ============================ APLICACIÓN EN CALIENTE ============================
    private void aplicarExpiracionJwt() {
        String valor = cache.get(K_JWT_EXPIRATION);
        if (valor == null || valor.isBlank()) {
            return;
        }
        try {
            long ms = Long.parseLong(valor.trim());
            if (ms > 0) {
                jwtUtil.actualizarExpiracion(ms);
                log.info("jwt.expiration aplicado en caliente: {} ms", ms);
            }
        } catch (NumberFormatException ex) {
            log.warn("jwt.expiration almacenado no es numérico: {}", valor);
        }
    }

    private void sincronizarSesionLegacy(Map<String, String> valores) {
        for (String clave : LEGACY) {
            if (!valores.containsKey(clave)) {
                continue;
            }
            try {
                configuracionService.setValor(clave, normalizar(valores.get(clave)));
            } catch (Exception ex) {
                log.warn("No se pudo sincronizar '{}' con la tabla configuracion: {}", clave, ex.getMessage());
            }
        }
    }

    private void sincronizarSmtp(Map<String, String> valores) {
        if (!valores.containsKey(K_SMTP_USUARIO) && !valores.containsKey(K_SMTP_PASSWORD)) {
            return;
        }
        SmtpConfiguracionService smtp = smtpConfiguracionProvider.getIfAvailable();
        if (smtp == null) {
            return;
        }
        try {
            CorreoConfiguracionRequest request = new CorreoConfiguracionRequest();
            if (valores.containsKey(K_SMTP_USUARIO)) {
                String usuario = getValor(K_SMTP_USUARIO);
                if (usuario != null && !usuario.isBlank()) {
                    request.setUsuario(usuario);
                }
            }
            if (valores.containsKey(K_SMTP_PASSWORD)) {
                String password = getValor(K_SMTP_PASSWORD);
                if (password != null && !password.isBlank()) {
                    request.setPassword(password);
                }
            }
            if (request.getUsuario() == null && request.getPassword() == null) {
                return;
            }
            smtp.actualizarConfiguracion(request);
            log.info("Configuración SMTP sincronizada con el servicio de correo");
        } catch (Exception ex) {
            log.warn("No se pudo sincronizar la configuración SMTP: {}", ex.getMessage());
        }
    }

    // ============================ UTILIDADES ============================
    private void upsert(String clave, String valor, String usuario) {
        SystemConfiguration entity = repository.findByKey(clave)
                .orElseGet(() -> SystemConfiguration.builder().key(clave).build());
        entity.setValue(valor);
        entity.setDescription(DESCRIPCIONES.getOrDefault(clave, "Configuración dinámica del sistema"));
        entity.setUpdatedBy(usuario);
        repository.save(entity);
    }

    private boolean estaConfigurada(String clave) {
        String valor = getValor(clave);
        return valor != null && !valor.isBlank();
    }

    private String valorEfectivoAlmacenado(String clave, String valor) {
        if (valor == null) {
            return null;
        }
        if (SECRETAS.contains(clave)) {
            String descifrado = credencialCifrador.descifrar(valor);
            return descifrado != null ? descifrado : valor;
        }
        return valor;
    }

    private String normalizar(String valor) {
        return valor == null ? null : valor.trim();
    }

    private String usuarioActual() {
        try {
            return securityUtils.getUsuarioAutenticado().getUsuario();
        } catch (Exception ex) {
            return "sistema";
        }
    }

    private static Map<String, String> descripciones() {
        Map<String, String> mapa = new LinkedHashMap<>();
        mapa.put(K_TIEMPO_INACTIVIDAD, "Minutos de inactividad antes de cerrar la sesión");
        mapa.put(K_HORAS_CIERRE, "Horas de cierre de turno (formato 24h separadas por coma)");
        mapa.put(K_INTENTOS, "Intentos fallidos máximos antes de bloquear al usuario");
        mapa.put(K_BLOQUEO, "Minutos de bloqueo tras superar los intentos fallidos");
        mapa.put(K_SMTP_USUARIO, "Usuario SMTP para el envío de correos");
        mapa.put(K_SMTP_PASSWORD, "Contraseña SMTP cifrada en reposo");
        mapa.put(K_JSONPE, "API key de JSON.pe para consultas RENIEC");
        mapa.put(K_CLOUD_NAME, "Cloud name de Cloudinary");
        mapa.put(K_CLOUD_API_KEY, "API key de Cloudinary");
        mapa.put(K_CLOUD_API_SECRET, "API secret de Cloudinary cifrado en reposo");
        mapa.put(K_JWT_EXPIRATION, "Tiempo de expiración del token JWT en milisegundos");
        return Map.copyOf(mapa);
    }
}
