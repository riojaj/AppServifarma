package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.CorreoConfiguracionRequest;
import com.example.proyecto.app.dto.request.ParametroSistemaRequest;
import com.example.proyecto.app.dto.response.CorreoConfiguracionResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.service.SmtpConfig;
import com.example.proyecto.app.service.SmtpConfiguracionService;
import com.example.proyecto.app.util.CredencialCifrador;
import com.example.proyecto.app.util.SaneadorErrores;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Properties;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class SmtpConfiguracionServiceImpl implements SmtpConfiguracionService {

    private static final String CLAVE_ACTIVO = "correo_activo";
    private static final String CLAVE_HOST = "smtp_host";
    private static final String CLAVE_PUERTO = "smtp_puerto";
    private static final String CLAVE_USUARIO = "smtp_usuario";
    private static final String CLAVE_PASSWORD = "smtp_password";
    private static final String CLAVE_SEGURIDAD = "smtp_seguridad";
    private static final String CLAVE_REMITENTE = "correo_remitente";
    private static final String CLAVE_NOMBRE_REMITENTE = "correo_nombre_remitente";
    private static final String CLAVE_REINTENTOS = "correo_reintentos";
    private static final String CLAVE_INTERVALO_REINTENTO = "correo_intervalo_reintento_min";
    private static final String CLAVE_TIMEOUT = "correo_timeout_segundos";
    private static final String CLAVE_RETENCION = "correo_retencion_dias";

    private static final int PUERTO_DEFECTO = 587;
    private static final int REINTENTOS_DEFECTO = 3;
    private static final int INTERVALO_DEFECTO = 3;
    private static final int TIMEOUT_DEFECTO = 10;
    private static final int RETENCION_DEFECTO = 90;
    private static final String SEGURIDAD_STARTTLS = "STARTTLS";
    private static final String SEGURIDAD_SSL = "SSL";
    private static final String NOMBRE_REMITENTE_DEFECTO = "ServiFarma";

    private static final Pattern PATRON_HOST = Pattern.compile(
            "^[a-zA-Z0-9]([a-zA-Z0-9\\-.]*[a-zA-Z0-9])?$");
    private static final Pattern PATRON_EMAIL = Pattern.compile(
            "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final ParametroSistemaService parametroSistemaService;
    private final Environment environment;
    private final CredencialCifrador credencialCifrador;
    private final AuditoriaRegistroService auditoriaRegistroService;

    private volatile JavaMailSenderImpl mailSenderCache;

    @Override
    public CorreoConfiguracionResponse obtenerConfiguracion() {
        SmtpConfig config = obtenerConfigEfectiva();
        return CorreoConfiguracionResponse.builder()
                .activo(config.activo())
                .host(config.host())
                .puerto(config.puerto())
                .usuario(config.usuario())
                .passwordConfigurada(config.password() != null && !config.password().isBlank())
                .seguridad(config.seguridad())
                .remitente(config.remitente())
                .nombreRemitente(config.nombreRemitente())
                .reintentos(config.reintentos())
                .intervaloReintentoMin(config.intervaloReintentoMin())
                .timeoutSegundos(config.timeoutSegundos())
                .retencionDias(config.retencionDias())
                .build();
    }

    @Override
    @Transactional
    public CorreoConfiguracionResponse actualizarConfiguracion(CorreoConfiguracionRequest request) {
        if (request == null) {
            throw new ParametroInvalidoException("La configuración SMTP es obligatoria");
        }
        if (request.getSeguridad() != null && !request.getSeguridad().isBlank()) {
            String seguridadSolicitada = request.getSeguridad().trim().toUpperCase();
            if (!SEGURIDAD_STARTTLS.equals(seguridadSolicitada)
                    && !SEGURIDAD_SSL.equals(seguridadSolicitada)) {
                throw new ParametroInvalidoException("La seguridad SMTP debe ser STARTTLS o SSL");
            }
        }

        SmtpConfig actual = obtenerConfigEfectiva();
        boolean activo = request.getActivo() != null ? request.getActivo() : actual.activo();
        String host = request.getHost() != null ? limpiar(request.getHost()) : actual.host();
        int puerto = request.getPuerto() != null ? request.getPuerto() : actual.puerto();
        String usuario = request.getUsuario() != null ? limpiar(request.getUsuario()) : actual.usuario();
        String seguridad = request.getSeguridad() != null
                ? normalizarSeguridad(request.getSeguridad())
                : actual.seguridad();
        String remitente = request.getRemitente() != null ? limpiar(request.getRemitente()) : actual.remitente();
        String nombreRemitente = request.getNombreRemitente() != null
                ? limpiar(request.getNombreRemitente())
                : actual.nombreRemitente();
        int reintentos = request.getReintentos() != null ? request.getReintentos() : actual.reintentos();
        int intervalo = request.getIntervaloReintentoMin() != null
                ? request.getIntervaloReintentoMin()
                : actual.intervaloReintentoMin();
        int timeout = request.getTimeoutSegundos() != null
                ? request.getTimeoutSegundos()
                : actual.timeoutSegundos();
        int retencion = request.getRetencionDias() != null
                ? request.getRetencionDias()
                : actual.retencionDias();

        boolean passwordModificada = request.getPassword() != null && !request.getPassword().isBlank();
        String passwordAlmacenado = valor(CLAVE_PASSWORD, "");
        String passwordParaValidar = passwordModificada ? request.getPassword() : actual.password();

        validar(activo, host, puerto, usuario, passwordParaValidar, seguridad,
                remitente, nombreRemitente, reintentos, intervalo, timeout, retencion);

        String passwordGuardar = passwordModificada
                ? credencialCifrador.cifrar(request.getPassword())
                : passwordAlmacenado;

        guardar(CLAVE_ACTIVO, Boolean.toString(activo), "Activa el envío automático de correos (RF40)");
        guardar(CLAVE_HOST, valorSeguro(host), "Servidor SMTP para el envío de correos (RF40)");
        guardar(CLAVE_PUERTO, Integer.toString(puerto), "Puerto SMTP (RF40)");
        guardar(CLAVE_USUARIO, valorSeguro(usuario), "Usuario SMTP (RF40)");
        guardar(CLAVE_PASSWORD, valorSeguro(passwordGuardar), "Contraseña SMTP cifrada en reposo (RF40)");
        guardar(CLAVE_SEGURIDAD, seguridad, "Seguridad SMTP: STARTTLS o SSL (RF40)");
        guardar(CLAVE_REMITENTE, valorSeguro(remitente), "Correo remitente de las notificaciones (RF40)");
        guardar(CLAVE_NOMBRE_REMITENTE, valorSeguro(nombreRemitente), "Nombre visible del remitente (RF40)");
        guardar(CLAVE_REINTENTOS, Integer.toString(reintentos), "Reintentos por correo (RF40)");
        guardar(CLAVE_INTERVALO_REINTENTO, Integer.toString(intervalo),
                "Minutos entre reintentos de correo (RF40)");
        guardar(CLAVE_TIMEOUT, Integer.toString(timeout), "Timeout SMTP en segundos (RF40)");
        guardar(CLAVE_RETENCION, Integer.toString(retencion),
                "Días de retención de correos enviados (RF40)");

        invalidarCache();

        String resumenAnterior = resumen(actual, false);
        String resumenNuevo = resumen(new SmtpConfig(activo, host, puerto, usuario, null, seguridad,
                remitente, nombreRemitente, reintentos, intervalo, timeout, retencion), false);
        auditoriaRegistroService.registrar(AuditoriaEvento.Accion.CORREO_CONFIGURACION_ACTUALIZADA,
                "CORREOS", "Configuración SMTP actualizada",
                SaneadorErrores.sanear(resumenAnterior), SaneadorErrores.sanear(resumenNuevo), "SMTP");

        if (passwordModificada) {
            auditoriaRegistroService.registrar(AuditoriaEvento.Accion.CORREO_CONTRASENA_MODIFICADA,
                    "CORREOS", "Contraseña SMTP modificada", null, null, "SMTP");
        }

        log.info("Configuración SMTP actualizada. activo={}, host={}, puerto={}, seguridad={}",
                activo, host, puerto, seguridad);
        return obtenerConfiguracion();
    }

    @Override
    public SmtpConfig obtenerConfigEfectiva() {
        String host = valor(CLAVE_HOST, "");
        if (host == null || host.isBlank()) {
            host = environment.getProperty("spring.mail.host", "");
        }

        String usuario = valor(CLAVE_USUARIO, "");
        if (usuario == null || usuario.isBlank()) {
            usuario = environment.getProperty("spring.mail.username", "");
        }

        String passwordAlmacenado = valor(CLAVE_PASSWORD, "");
        String password;
        if (passwordAlmacenado == null || passwordAlmacenado.isBlank()) {
            password = environment.getProperty("spring.mail.password", "");
        } else {
            password = credencialCifrador.descifrar(passwordAlmacenado);
        }

        int puerto = parsearEntero(valor(CLAVE_PUERTO, ""),
                parsearEntero(environment.getProperty("spring.mail.port", ""), PUERTO_DEFECTO));

        String seguridad = normalizarSeguridad(valor(CLAVE_SEGURIDAD, SEGURIDAD_STARTTLS));

        String remitente = valor(CLAVE_REMITENTE, "");
        if (remitente == null || remitente.isBlank()) {
            remitente = usuario;
        }

        String nombreRemitente = valor(CLAVE_NOMBRE_REMITENTE, NOMBRE_REMITENTE_DEFECTO);
        if (nombreRemitente == null || nombreRemitente.isBlank()) {
            nombreRemitente = NOMBRE_REMITENTE_DEFECTO;
        }

        boolean activo = Boolean.parseBoolean(valor(CLAVE_ACTIVO, "false"));
        int reintentos = parsearEntero(valor(CLAVE_REINTENTOS, ""), REINTENTOS_DEFECTO);
        int intervalo = parsearEntero(valor(CLAVE_INTERVALO_REINTENTO, ""), INTERVALO_DEFECTO);
        int timeout = parsearEntero(valor(CLAVE_TIMEOUT, ""), TIMEOUT_DEFECTO);
        int retencion = parsearEntero(valor(CLAVE_RETENCION, ""), RETENCION_DEFECTO);

        return new SmtpConfig(activo, limpiar(host), puerto, limpiar(usuario), password,
                seguridad, limpiar(remitente), limpiar(nombreRemitente), reintentos,
                intervalo, timeout, retencion);
    }

    @Override
    public JavaMailSender obtenerMailSender() {
        JavaMailSenderImpl cache = mailSenderCache;
        if (cache == null) {
            synchronized (this) {
                cache = mailSenderCache;
                if (cache == null) {
                    cache = construirMailSender(obtenerConfigEfectiva());
                    mailSenderCache = cache;
                }
            }
        }
        return cache;
    }

    @Override
    public void invalidarCache() {
        synchronized (this) {
            mailSenderCache = null;
        }
    }

    @Override
    public boolean estaActivo() {
        return Boolean.parseBoolean(valor(CLAVE_ACTIVO, "false"));
    }

    @Override
    public int obtenerReintentos() {
        return parsearEntero(valor(CLAVE_REINTENTOS, ""), REINTENTOS_DEFECTO);
    }

    @Override
    public int obtenerIntervaloReintentoMin() {
        return parsearEntero(valor(CLAVE_INTERVALO_REINTENTO, ""), INTERVALO_DEFECTO);
    }

    @Override
    public int obtenerTimeoutSegundos() {
        return parsearEntero(valor(CLAVE_TIMEOUT, ""), TIMEOUT_DEFECTO);
    }

    @Override
    public int obtenerRetencionDias() {
        return parsearEntero(valor(CLAVE_RETENCION, ""), RETENCION_DEFECTO);
    }

    private JavaMailSenderImpl construirMailSender(SmtpConfig config) {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost(config.host());
        mailSender.setPort(config.puerto());
        if (config.usuario() != null && !config.usuario().isBlank()) {
            mailSender.setUsername(config.usuario());
        }
        if (config.password() != null && !config.password().isBlank()) {
            mailSender.setPassword(config.password());
        }
        mailSender.setDefaultEncoding("UTF-8");

        int timeoutMs = Math.max(config.timeoutSegundos(), 1) * 1000;
        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", Boolean.toString(
                config.usuario() != null && !config.usuario().isBlank()));
        props.put("mail.smtp.connectiontimeout", Integer.toString(timeoutMs));
        props.put("mail.smtp.timeout", Integer.toString(timeoutMs));
        props.put("mail.smtp.writetimeout", Integer.toString(timeoutMs));
        props.put("mail.debug", "false");
        props.put("mail.smtp.ssl.protocols", "TLSv1.2");
        if (config.host() != null && !config.host().isBlank()) {
            props.put("mail.smtp.ssl.trust", config.host());
        }
        boolean ssl = SEGURIDAD_SSL.equalsIgnoreCase(config.seguridad());
        props.put("mail.smtp.ssl.enable", Boolean.toString(ssl));
        props.put("mail.smtp.starttls.enable", Boolean.toString(!ssl));
        props.put("mail.smtp.starttls.required", Boolean.toString(!ssl));
        return mailSender;
    }

    private void validar(boolean activo, String host, int puerto, String usuario, String password,
                         String seguridad, String remitente, String nombreRemitente,
                         int reintentos, int intervalo, int timeout, int retencion) {
        if (host != null && !host.isBlank() && !PATRON_HOST.matcher(host).matches()) {
            throw new ParametroInvalidoException("El host SMTP no tiene un formato válido");
        }
        if (puerto < 1 || puerto > 65535) {
            throw new ParametroInvalidoException("El puerto SMTP debe estar entre 1 y 65535");
        }
        if (!SEGURIDAD_STARTTLS.equals(seguridad) && !SEGURIDAD_SSL.equals(seguridad)) {
            throw new ParametroInvalidoException("La seguridad SMTP debe ser STARTTLS o SSL");
        }
        if (remitente != null && !remitente.isBlank() && !PATRON_EMAIL.matcher(remitente).matches()) {
            throw new ParametroInvalidoException("El correo remitente no tiene un formato válido");
        }
        if (nombreRemitente != null && nombreRemitente.length() > 100) {
            throw new ParametroInvalidoException("El nombre del remitente no puede exceder 100 caracteres");
        }
        if (reintentos < 0 || reintentos > 20) {
            throw new ParametroInvalidoException("Los reintentos deben estar entre 0 y 20");
        }
        if (intervalo < 1 || intervalo > 1440) {
            throw new ParametroInvalidoException("El intervalo de reintento debe estar entre 1 y 1440 minutos");
        }
        if (timeout < 1 || timeout > 120) {
            throw new ParametroInvalidoException("El timeout SMTP debe estar entre 1 y 120 segundos");
        }
        if (retencion < 1 || retencion > 3650) {
            throw new ParametroInvalidoException("La retención de correos debe estar entre 1 y 3650 días");
        }
        if (activo) {
            if (host == null || host.isBlank()) {
                throw new ParametroInvalidoException("Debe indicar el host SMTP para activar el correo");
            }
            if (usuario == null || usuario.isBlank()) {
                throw new ParametroInvalidoException("Debe indicar el usuario SMTP para activar el correo");
            }
            if (password == null || password.isBlank()) {
                throw new ParametroInvalidoException("Debe indicar la contraseña SMTP para activar el correo");
            }
            if (remitente == null || remitente.isBlank()) {
                throw new ParametroInvalidoException("Debe indicar el correo remitente para activar el correo");
            }
        }
    }

    private String resumen(SmtpConfig config, boolean incluirPassword) {
        String base = "activo=" + config.activo()
                + ", host=" + nuloSeguro(config.host())
                + ", puerto=" + config.puerto()
                + ", usuario=" + nuloSeguro(config.usuario())
                + ", seguridad=" + config.seguridad()
                + ", remitente=" + nuloSeguro(config.remitente())
                + ", nombreRemitente=" + nuloSeguro(config.nombreRemitente())
                + ", reintentos=" + config.reintentos()
                + ", intervaloReintentoMin=" + config.intervaloReintentoMin()
                + ", timeoutSegundos=" + config.timeoutSegundos()
                + ", retencionDias=" + config.retencionDias();
        return incluirPassword ? base + ", passwordConfigurada=" + (config.password() != null) : base;
    }

    private void guardar(String clave, String valor, String descripcion) {
        if (parametroSistemaService.existePorClave(clave)) {
            parametroSistemaService.actualizarValorPorClave(clave, valor);
        } else {
            parametroSistemaService.crearParametro(ParametroSistemaRequest.builder()
                    .clave(clave)
                    .valor(valor)
                    .descripcion(descripcion)
                    .build());
        }
    }

    private String valor(String clave, String valorDefecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        return valor != null ? valor : valorDefecto;
    }

    private int parsearEntero(String valor, int defecto) {
        if (valor == null || valor.isBlank()) {
            return defecto;
        }
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            return defecto;
        }
    }

    private String normalizarSeguridad(String seguridad) {
        if (seguridad == null || seguridad.isBlank()) {
            return SEGURIDAD_STARTTLS;
        }
        String normalizado = seguridad.trim().toUpperCase();
        return SEGURIDAD_SSL.equals(normalizado) ? SEGURIDAD_SSL : SEGURIDAD_STARTTLS;
    }

    private String limpiar(String valor) {
        return valor == null ? null : valor.trim();
    }

    private String valorSeguro(String valor) {
        return valor == null ? "" : valor;
    }

    private String nuloSeguro(String valor) {
        return valor == null ? "" : valor;
    }
}
