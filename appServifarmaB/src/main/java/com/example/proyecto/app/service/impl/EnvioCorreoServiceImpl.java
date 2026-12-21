package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.response.CorreoPruebaResponse;
import com.example.proyecto.app.entity.CorreoAdjunto;
import com.example.proyecto.app.entity.CorreoCola;
import com.example.proyecto.app.entity.CorreoCola.EstadoCorreo;
import com.example.proyecto.app.entity.CorreoCola.TipoCorreo;
import com.example.proyecto.app.entity.CorreoIntento;
import com.example.proyecto.app.entity.CorreoIntento.ResultadoIntento;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.repository.CorreoAdjuntoRepository;
import com.example.proyecto.app.repository.CorreoColaRepository;
import com.example.proyecto.app.repository.CorreoIntentoRepository;
import com.example.proyecto.app.service.EnvioCorreoService;
import com.example.proyecto.app.service.SmtpConfig;
import com.example.proyecto.app.service.SmtpConfiguracionService;
import com.example.proyecto.app.util.SecurityUtils;
import com.example.proyecto.app.util.SaneadorErrores;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.net.ssl.SSLException;
import java.io.UnsupportedEncodingException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class EnvioCorreoServiceImpl implements EnvioCorreoService {

    private static final int LOTE_PENDIENTES = 20;
    private static final int LOTE_DESPACHO = 10;
    private static final long PAUSA_ENTRE_ENVIOS_MS = 250L;
    private static final int MINUTOS_RECUPERACION_ENVIANDO = 10;
    private static final Pattern PATRON_EMAIL = Pattern.compile(
            "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final CorreoColaRepository correoColaRepository;
    private final CorreoIntentoRepository correoIntentoRepository;
    private final CorreoAdjuntoRepository correoAdjuntoRepository;
    private final SmtpConfiguracionService smtpConfiguracionService;
    private final SecurityUtils securityUtils;
    private final PlatformTransactionManager transactionManager;

    @Override
    public CorreoCola encolar(TipoCorreo tipo, String destinatario, String asunto,
                              String cuerpoHtml, String cuerpoTexto, String claveIdempotencia,
                              String referencia, byte[] adjunto, String nombreAdjunto,
                              String tipoContenidoAdjunto) {
        try {
            return ejecutarEnNuevaTransaccion(tipo, destinatario, asunto, cuerpoHtml, cuerpoTexto,
                    claveIdempotencia, referencia, adjunto, nombreAdjunto, tipoContenidoAdjunto);
        } catch (DataIntegrityViolationException e) {
            Optional<CorreoCola> existente =
                    correoColaRepository.findByClaveIdempotencia(claveIdempotencia);
            if (existente.isPresent()) {
                return existente.get();
            }
            throw e;
        }
    }

    @Override
    public CorreoCola encolarSeguro(TipoCorreo tipo, String destinatario, String asunto,
                                    String cuerpoHtml, String cuerpoTexto, String claveIdempotencia,
                                    String referencia, byte[] adjunto, String nombreAdjunto,
                                    String tipoContenidoAdjunto) {
        try {
            return ejecutarEnNuevaTransaccion(tipo, destinatario, asunto, cuerpoHtml, cuerpoTexto,
                    claveIdempotencia, referencia, adjunto, nombreAdjunto, tipoContenidoAdjunto);
        } catch (DataIntegrityViolationException e) {
            Optional<CorreoCola> existente =
                    correoColaRepository.findByClaveIdempotencia(claveIdempotencia);
            if (existente.isPresent()) {
                return existente.get();
            }
            log.error("No se pudo encolar el correo tipo {} para {}; la operación de negocio continúa",
                    tipo, destinatario, e);
            return null;
        } catch (DataAccessException e) {
            log.error("No se pudo encolar el correo tipo {} para {}; la operación de negocio continúa",
                    tipo, destinatario, e);
            return null;
        }
    }

    private CorreoCola ejecutarEnNuevaTransaccion(TipoCorreo tipo, String destinatario, String asunto,
                                                  String cuerpoHtml, String cuerpoTexto,
                                                  String claveIdempotencia, String referencia,
                                                  byte[] adjunto, String nombreAdjunto,
                                                  String tipoContenidoAdjunto) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template.execute(status -> guardarEnCola(tipo, destinatario, asunto,
                cuerpoHtml, cuerpoTexto, claveIdempotencia, referencia, adjunto,
                nombreAdjunto, tipoContenidoAdjunto));
    }

    @Override
    public int procesarPendientes() {
        if (!smtpConfiguracionService.estaActivo()) {
            log.debug("El envío automático de correos está desactivado");
            return 0;
        }

        recuperarColgados();
        LocalDateTime ahora = LocalDateTime.now();
        List<CorreoCola> pendientes = correoColaRepository.buscarPendientesVencidos(
                EstadoCorreo.PENDIENTE, ahora, PageRequest.of(0, LOTE_PENDIENTES));
        int enviados = 0;
        for (CorreoCola correo : pendientes) {
            if (correoColaRepository.reclamar(correo.getId(), EstadoCorreo.PENDIENTE,
                    EstadoCorreo.ENVIANDO, ahora) != 1) {
                continue;
            }
            try {
                if (procesarCorreo(correo.getId())) {
                    enviados++;
                }
            } catch (DataAccessException e) {
                log.error("Error de acceso a datos al procesar el correo {}", correo.getId(), e);
            } catch (IllegalStateException e) {
                log.error("Error de configuración al procesar el correo {}", correo.getId(),
                        SaneadorErrores.sanear(e));
            }
        }
        if (!pendientes.isEmpty()) {
            log.info("Procesamiento de cola de correos: {} candidatos, {} enviados",
                    pendientes.size(), enviados);
        }
        return enviados;
    }

    @Override
    public int recuperarColgados() {
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime limite = ahora.minusMinutes(MINUTOS_RECUPERACION_ENVIANDO);
        int recuperados = correoColaRepository.recuperarColgados(
                EstadoCorreo.PENDIENTE, EstadoCorreo.ENVIANDO, ahora, limite);
        if (recuperados > 0) {
            log.warn("Se recuperaron {} correos que quedaron en ENVIANDO por más de {} minutos",
                    recuperados, MINUTOS_RECUPERACION_ENVIANDO);
        }
        return recuperados;
    }

    @Override
    public int verificarYDespacharEnEsperaConexion() {
        if (!smtpConfiguracionService.estaActivo()) {
            return 0;
        }
        if (!verificarConectividad()) {
            return 0;
        }

        List<CorreoCola> enEspera = correoColaRepository.buscarPorEstadoOrdenAntiguedad(
                EstadoCorreo.EN_ESPERA_CONEXION, PageRequest.of(0, LOTE_DESPACHO));
        if (enEspera.isEmpty()) {
            return 0;
        }

        log.info("Conectividad SMTP restablecida: despachando {} correos en espera", enEspera.size());
        int enviados = 0;
        for (CorreoCola correo : enEspera) {
            LocalDateTime ahora = LocalDateTime.now();
            if (correoColaRepository.reclamar(correo.getId(), EstadoCorreo.EN_ESPERA_CONEXION,
                    EstadoCorreo.ENVIANDO, ahora) != 1) {
                continue;
            }
            try {
                if (procesarCorreo(correo.getId())) {
                    enviados++;
                }
            } catch (DataAccessException e) {
                log.error("Error de acceso a datos al despachar el correo {}", correo.getId(), e);
            } catch (IllegalStateException e) {
                log.error("Error de configuración al despachar el correo {}", correo.getId(),
                        SaneadorErrores.sanear(e));
            }
            pausarEntreEnvios();
        }
        return enviados;
    }

    @Override
    public int limpiarEnviadosAntiguos() {
        int dias = smtpConfiguracionService.obtenerRetencionDias();
        LocalDateTime limite = LocalDateTime.now().minusDays(dias);
        int adjuntos = correoAdjuntoRepository.eliminarPorCorreosEnviadosAntes(
                EstadoCorreo.ENVIADO, limite);
        int intentos = correoIntentoRepository.eliminarPorCorreosEnviadosAntes(
                EstadoCorreo.ENVIADO, limite);
        int correos = correoColaRepository.eliminarEnviadosAntes(EstadoCorreo.ENVIADO, limite);
        if (correos > 0) {
            log.info("Limpieza de correos: {} correos enviados, {} intentos y {} adjuntos "
                    + "anteriores a {} eliminados", correos, intentos, adjuntos, limite);
        }
        return correos;
    }

    @Override
    public CorreoPruebaResponse enviarPrueba(String destinatario) {
        String destino = resolverDestinatarioPrueba(destinatario);
        LocalDateTime fecha = LocalDateTime.now();
        try {
            enviarMensaje(destino, "Correo de prueba - ServiFarma",
                    "<p>Este es un correo de prueba enviado desde ServiFarma.</p>",
                    "Este es un correo de prueba enviado desde ServiFarma.", null);
            return CorreoPruebaResponse.builder()
                    .enviado(true)
                    .mensaje("Correo de prueba enviado correctamente")
                    .destinatario(destino)
                    .fecha(fecha)
                    .build();
        } catch (MailAuthenticationException e) {
            log.error("Fallo de autenticación al enviar correo de prueba: {}",
                    SaneadorErrores.sanear(e));
            return respuestaPruebaFallida(destino, fecha, e);
        } catch (MailSendException e) {
            log.error("Fallo de envío del correo de prueba: {}", SaneadorErrores.sanear(e));
            return respuestaPruebaFallida(destino, fecha, e);
        } catch (MessagingException e) {
            log.error("Fallo al construir el correo de prueba: {}", SaneadorErrores.sanear(e));
            return respuestaPruebaFallida(destino, fecha, e);
        } catch (IllegalStateException e) {
            log.error("Configuración SMTP inválida para el correo de prueba: {}",
                    SaneadorErrores.sanear(e));
            return respuestaPruebaFallida(destino, fecha, e);
        }
    }

    private CorreoCola guardarEnCola(TipoCorreo tipo, String destinatario, String asunto,
                                     String cuerpoHtml, String cuerpoTexto, String claveIdempotencia,
                                     String referencia, byte[] adjunto, String nombreAdjunto,
                                     String tipoContenidoAdjunto) {
        Optional<CorreoCola> existente = correoColaRepository.findByClaveIdempotencia(claveIdempotencia);
        if (existente.isPresent()) {
            return existente.get();
        }

        CorreoCola correo = CorreoCola.builder()
                .tipo(tipo)
                .destinatario(destinatario)
                .asunto(asunto)
                .cuerpoHtml(cuerpoHtml)
                .cuerpoTexto(cuerpoTexto)
                .estado(EstadoCorreo.PENDIENTE)
                .intentos(0)
                .proximoIntento(LocalDateTime.now())
                .claveIdempotencia(claveIdempotencia)
                .referencia(referencia)
                .adjuntoNombre(adjunto != null && adjunto.length > 0 ? nombreAdjunto : null)
                .fechaCreacion(LocalDateTime.now())
                .build();
        completarUsuario(correo);

        correo = correoColaRepository.saveAndFlush(correo);

        if (adjunto != null && adjunto.length > 0) {
            CorreoAdjunto archivo = CorreoAdjunto.builder()
                    .correo(correo)
                    .nombreArchivo(nombreAdjunto != null && !nombreAdjunto.isBlank()
                            ? nombreAdjunto : "adjunto.pdf")
                    .tipoContenido(tipoContenidoAdjunto != null && !tipoContenidoAdjunto.isBlank()
                            ? tipoContenidoAdjunto : "application/pdf")
                    .contenido(adjunto)
                    .build();
            correoAdjuntoRepository.save(archivo);
        }
        return correo;
    }

    private void completarUsuario(CorreoCola correo) {
        try {
            Usuario usuario = securityUtils.getUsuarioAutenticado();
            correo.setUsuarioId(usuario.getId());
            correo.setUsuarioNombre(usuario.getUsuario());
        } catch (IllegalStateException | ResourceNotFoundException e) {
            correo.setUsuarioNombre("SISTEMA");
        }
    }

    private boolean procesarCorreo(Long idCorreo) {
        CorreoCola correo = correoColaRepository.findById(idCorreo).orElse(null);
        if (correo == null || correo.getEstado() != EstadoCorreo.ENVIANDO) {
            return false;
        }

        try {
            CorreoAdjunto adjunto = correoAdjuntoRepository.findByCorreoId(correo.getId()).orElse(null);
            enviarMensaje(correo.getDestinatario(), correo.getAsunto(), correo.getCuerpoHtml(),
                    correo.getCuerpoTexto(), adjunto);
            marcarEnviado(correo);
            return true;
        } catch (MailAuthenticationException e) {
            manejarFallo(correo, e, ResultadoIntento.ERROR_AUTENTICACION, true);
        } catch (MailParseException e) {
            manejarFallo(correo, e, ResultadoIntento.ERROR_VALIDACION, true);
        } catch (MailSendException e) {
            evaluarFallo(correo, e);
        } catch (MessagingException e) {
            evaluarFallo(correo, e);
        } catch (IllegalStateException e) {
            manejarFallo(correo, e, ResultadoIntento.ERROR_VALIDACION, true);
        }
        return false;
    }

    private void evaluarFallo(CorreoCola correo, Exception error) {
        if (esErrorConexion(error)) {
            manejarFallo(correo, error, ResultadoIntento.ERROR_CONEXION, false);
            return;
        }
        if (esErrorPermanente(error)) {
            manejarFallo(correo, error, ResultadoIntento.ERROR_VALIDACION, true);
            return;
        }
        manejarFallo(correo, error, ResultadoIntento.FALLIDO, false);
    }

    private void manejarFallo(CorreoCola correo, Exception error, ResultadoIntento resultado,
                              boolean definitivo) {
        LocalDateTime ahora = LocalDateTime.now();
        int intentos = (correo.getIntentos() != null ? correo.getIntentos() : 0) + 1;
        int maxIntentos = 1 + Math.max(smtpConfiguracionService.obtenerReintentos(), 0);
        correo.setIntentos(intentos);
        correo.setUltimoError(SaneadorErrores.sanear(error));
        correo.setFechaUltimoIntento(ahora);

        if (definitivo) {
            correo.setEstado(EstadoCorreo.FALLIDO);
            correo.setProximoIntento(null);
        } else if (resultado == ResultadoIntento.ERROR_CONEXION) {
            if (intentos < maxIntentos) {
                correo.setEstado(EstadoCorreo.PENDIENTE);
                correo.setProximoIntento(ahora.plusMinutes(
                        smtpConfiguracionService.obtenerIntervaloReintentoMin()));
            } else {
                correo.setEstado(EstadoCorreo.EN_ESPERA_CONEXION);
                correo.setProximoIntento(null);
            }
        } else if (intentos < maxIntentos) {
            correo.setEstado(EstadoCorreo.PENDIENTE);
            correo.setProximoIntento(ahora.plusMinutes(
                    smtpConfiguracionService.obtenerIntervaloReintentoMin()));
        } else {
            correo.setEstado(EstadoCorreo.FALLIDO);
            correo.setProximoIntento(null);
        }

        correoColaRepository.save(correo);
        registrarIntento(correo, resultado, SaneadorErrores.sanear(error));
        log.warn("Correo {} falló en el intento {}/{} ({}): {}", correo.getId(), intentos,
                maxIntentos, resultado, SaneadorErrores.sanear(error), error);
    }

    private void marcarEnviado(CorreoCola correo) {
        LocalDateTime ahora = LocalDateTime.now();
        correo.setEstado(EstadoCorreo.ENVIADO);
        correo.setFechaEnvio(ahora);
        correo.setFechaUltimoIntento(ahora);
        correo.setProximoIntento(null);
        correo.setUltimoError(null);
        correo.setIntentos((correo.getIntentos() != null ? correo.getIntentos() : 0) + 1);
        correoColaRepository.save(correo);
        registrarIntento(correo, ResultadoIntento.EXITOSO, null);
        log.info("Correo {} enviado correctamente a {}", correo.getId(), correo.getDestinatario());
    }

    private void registrarIntento(CorreoCola correo, ResultadoIntento resultado, String causa) {
        try {
            correoIntentoRepository.save(CorreoIntento.builder()
                    .correo(correo)
                    .fechaIntento(LocalDateTime.now())
                    .resultado(resultado)
                    .causa(causa)
                    .build());
        } catch (DataAccessException e) {
            log.error("No se pudo guardar el historial del intento del correo {}", correo.getId(), e);
        }
    }

    private void enviarMensaje(String destinatario, String asunto, String cuerpoHtml,
                               String cuerpoTexto, CorreoAdjunto adjunto) throws MessagingException {
        SmtpConfig config = smtpConfiguracionService.obtenerConfigEfectiva();
        if (config.host() == null || config.host().isBlank()) {
            throw new IllegalStateException("Configuración SMTP incompleta: falta el host");
        }
        if (config.usuario() == null || config.usuario().isBlank()) {
            throw new IllegalStateException("Configuración SMTP incompleta: falta el usuario");
        }

        JavaMailSender mailSender = smtpConfiguracionService.obtenerMailSender();
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

        String remitente = config.remitente() != null && !config.remitente().isBlank()
                ? config.remitente() : config.usuario();
        try {
            helper.setFrom(remitente, config.nombreRemitente());
        } catch (UnsupportedEncodingException e) {
            throw new MessagingException("No se pudo establecer el nombre del remitente", e);
        }
        helper.setTo(destinatario);
        helper.setSubject(asunto != null ? asunto : "");

        String textoPlano = cuerpoTexto != null ? cuerpoTexto : "";
        if (cuerpoHtml != null && !cuerpoHtml.isBlank()) {
            helper.setText(textoPlano, cuerpoHtml);
        } else {
            helper.setText(textoPlano);
        }

        if (adjunto != null && adjunto.getContenido() != null && adjunto.getContenido().length > 0) {
            helper.addAttachment(adjunto.getNombreArchivo(),
                    new ByteArrayResource(adjunto.getContenido()), adjunto.getTipoContenido());
        }

        mailSender.send(message);
    }

    private boolean verificarConectividad() {
        try {
            SmtpConfig config = smtpConfiguracionService.obtenerConfigEfectiva();
            if (config.host() == null || config.host().isBlank()) {
                log.warn("No se verifica la conectividad SMTP: falta el host");
                return false;
            }
            JavaMailSender mailSender = smtpConfiguracionService.obtenerMailSender();
            if (!(mailSender instanceof JavaMailSenderImpl mailSenderImpl)) {
                log.warn("No se puede verificar la conectividad: el emisor no es JavaMailSenderImpl");
                return false;
            }
            mailSenderImpl.testConnection();
            return true;
        } catch (MailAuthenticationException e) {
            log.error("Verificación SMTP: autenticación fallida: {}", SaneadorErrores.sanear(e));
            return false;
        } catch (MessagingException e) {
            log.warn("Verificación SMTP sin conexión: {}", SaneadorErrores.sanear(e), e);
            return false;
        } catch (IllegalStateException e) {
            log.warn("Verificación SMTP no disponible: {}", SaneadorErrores.sanear(e));
            return false;
        }
    }

    private String resolverDestinatarioPrueba(String destinatario) {
        if (destinatario != null && !destinatario.isBlank()) {
            String limpio = destinatario.trim();
            if (!PATRON_EMAIL.matcher(limpio).matches()) {
                throw new ParametroInvalidoException("El correo destinatario de prueba no es válido");
            }
            return limpio;
        }

        try {
            Usuario usuario = securityUtils.getUsuarioAutenticado();
            if (usuario.getUsuario() != null && PATRON_EMAIL.matcher(usuario.getUsuario()).matches()) {
                return usuario.getUsuario();
            }
        } catch (IllegalStateException | ResourceNotFoundException e) {
            log.debug("No se pudo resolver el usuario autenticado para el correo de prueba");
        }

        SmtpConfig config = smtpConfiguracionService.obtenerConfigEfectiva();
        String remitente = config.remitente();
        if (remitente == null || remitente.isBlank()) {
            remitente = config.usuario();
        }
        if (remitente == null || remitente.isBlank()
                || !PATRON_EMAIL.matcher(remitente).matches()) {
            throw new ParametroInvalidoException(
                    "Indique el destinatario del correo de prueba o configure un remitente válido");
        }
        return remitente;
    }

    private CorreoPruebaResponse respuestaPruebaFallida(String destino, LocalDateTime fecha,
                                                        Exception error) {
        String mensaje = SaneadorErrores.sanear(error);
        if (error instanceof MailAuthenticationException) {
            mensaje = "No se pudo autenticar con el servidor SMTP. Revisa el usuario y la contraseña. "
                    + "Si usas Gmail, debes usar una contraseña de aplicación de 16 caracteres "
                    + "(generada con la verificación en dos pasos activada), no tu contraseña normal.";
        }
        return CorreoPruebaResponse.builder()
                .enviado(false)
                .mensaje(mensaje)
                .destinatario(destino)
                .fecha(fecha)
                .build();
    }

    private boolean esErrorConexion(Throwable error) {
        Throwable actual = error;
        int profundidad = 0;
        while (actual != null && profundidad < 8) {
            if (actual instanceof UnknownHostException
                    || actual instanceof ConnectException
                    || actual instanceof NoRouteToHostException
                    || actual instanceof SocketTimeoutException
                    || actual instanceof SocketException
                    || actual instanceof SSLException) {
                return true;
            }
            actual = actual.getCause();
            profundidad++;
        }
        String mensaje = error.getMessage();
        if (mensaje == null) {
            return false;
        }
        String normalizado = mensaje.toLowerCase();
        return normalizado.contains("connection refused")
                || normalizado.contains("timed out")
                || normalizado.contains("timeout")
                || normalizado.contains("unknownhost")
                || normalizado.contains("unknown host")
                || normalizado.contains("network is unreachable")
                || normalizado.contains("could not connect")
                || normalizado.contains("mail server connection failed");
    }

    private boolean esErrorPermanente(Throwable error) {
        if (error instanceof MailParseException) {
            return true;
        }
        Throwable actual = error;
        int profundidad = 0;
        while (actual != null && profundidad < 8) {
            if (actual instanceof AddressException
                    || actual instanceof jakarta.mail.internet.ParseException) {
                return true;
            }
            actual = actual.getCause();
            profundidad++;
        }
        String mensaje = error.getMessage();
        if (mensaje == null) {
            return false;
        }
        String normalizado = mensaje.toLowerCase();
        return normalizado.contains("invalid address")
                || normalizado.contains("illegal address")
                || normalizado.contains("invalid recipient")
                || normalizado.contains("address exception")
                || normalizado.contains("invalid header");
    }

    private void pausarEntreEnvios() {
        try {
            Thread.sleep(PAUSA_ENTRE_ENVIOS_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
