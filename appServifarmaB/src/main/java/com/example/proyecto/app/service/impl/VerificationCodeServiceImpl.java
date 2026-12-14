package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.service.SmtpConfig;
import com.example.proyecto.app.service.SmtpConfiguracionService;
import com.example.proyecto.app.service.VerificationCodeService;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class VerificationCodeServiceImpl implements VerificationCodeService {

    private static final int EXPIRACION_MINUTOS = 10;
    private static final int MAX_INTENTOS = 5;

    private final SmtpConfiguracionService smtpConfiguracionService;
    private final SecureRandom random = new SecureRandom();

    /** Un código pendiente por usuario. */
    private final Map<String, CodigoPendiente> pendientes = new ConcurrentHashMap<>();

    @Override
    public String generarYEnviar(String usuario, String correoDestino) {
        if (usuario == null || usuario.isBlank()) {
            throw new BusinessException("No se pudo identificar al administrador autenticado");
        }
        if (correoDestino == null || correoDestino.isBlank()) {
            throw new BusinessException(
                    "Tu usuario no tiene un correo configurado. Configúralo antes de usar la verificación por código.");
        }

        String codigo = generarCodigo();
        CodigoPendiente pendiente = new CodigoPendiente(
                codigo, LocalDateTime.now().plusMinutes(EXPIRACION_MINUTOS));
        pendientes.put(usuario, pendiente);

        try {
            enviarCorreo(correoDestino, codigo);
        } catch (Exception ex) {
            pendientes.remove(usuario);
            log.error("No se pudo enviar el código de verificación a {}: {}", correoDestino, ex.getMessage());
            throw new BusinessException(
                    "No se pudo enviar el código de verificación al correo del administrador. "
                            + "Verifica la configuración SMTP e inténtalo de nuevo.");
        }

        log.info("Código de verificación generado para el usuario '{}' (expira en {} minutos)",
                usuario, EXPIRACION_MINUTOS);
        return enmascararCorreo(correoDestino);
    }

    @Override
    public void validarYConsumir(String usuario, String codigo) {
        if (usuario == null || usuario.isBlank()) {
            throw new BusinessException("No se pudo identificar al administrador autenticado");
        }

        CodigoPendiente pendiente = pendientes.get(usuario);
        if (pendiente == null) {
            throw new BusinessException("No hay un código pendiente. Solicita uno nuevo.");
        }
        if (pendiente.expirado()) {
            pendientes.remove(usuario);
            throw new BusinessException("El código de verificación expiró. Solicita uno nuevo.");
        }
        if (codigo == null || !pendiente.getCodigo().equals(codigo.trim())) {
            pendiente.registrarIntento();
            if (pendiente.getIntentos() >= MAX_INTENTOS) {
                pendientes.remove(usuario);
                throw new BusinessException(
                        "Demasiados intentos incorrectos. Solicita un nuevo código de verificación.");
            }
            int restantes = MAX_INTENTOS - pendiente.getIntentos();
            throw new BusinessException(
                    "Código de verificación incorrecto. Te quedan " + restantes + " intento(s).");
        }

        // Código correcto: se consume para que no pueda reutilizarse.
        pendientes.remove(usuario);
        log.info("Código de verificación validado para el usuario '{}'", usuario);
    }

    private String generarCodigo() {
        int numero = 100_000 + random.nextInt(900_000);
        return Integer.toString(numero);
    }

    private void enviarCorreo(String destino, String codigo) throws Exception {
        SmtpConfig config = smtpConfiguracionService.obtenerConfigEfectiva();
        JavaMailSender mailSender = smtpConfiguracionService.obtenerMailSender();

        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
        helper.setTo(destino);

        String remitente = (config.remitente() != null && !config.remitente().isBlank())
                ? config.remitente()
                : config.usuario();
        if (remitente != null && !remitente.isBlank()) {
            helper.setFrom(remitente);
        }

        helper.setSubject("Código de verificación - ServiFarma");
        helper.setText(construirHtml(codigo), true);

        mailSender.send(message);
    }

    private String construirHtml(String codigo) {
        return """
                <div style="font-family: Arial, Helvetica, sans-serif; color:#1e293b; max-width:560px; margin:auto;">
                  <h2 style="color:#2563eb;">ServiFarma</h2>
                  <p>Se solicitó un cambio en la <strong>configuración de seguridad</strong> del sistema.</p>
                  <p>Tu código de verificación es:</p>
                  <p style="font-size:32px; font-weight:bold; letter-spacing:8px; color:#1d4ed8;
                            background:#eff6ff; padding:16px; text-align:center; border-radius:12px;">
                    %s
                  </p>
                  <p>Este código expira en <strong>%d minutos</strong>.</p>
                  <p style="color:#64748b; font-size:13px;">
                    Si no solicitaste este cambio, ignora este correo y revisa la seguridad de tu cuenta.
                  </p>
                </div>
                """.formatted(codigo, EXPIRACION_MINUTOS);
    }

    private String enmascararCorreo(String correo) {
        int arroba = correo.indexOf('@');
        if (arroba <= 0) {
            return "***";
        }
        String local = correo.substring(0, arroba);
        String dominio = correo.substring(arroba);
        String visible = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
        return visible + "****" + dominio;
    }

    private static final class CodigoPendiente {
        private final String codigo;
        private final LocalDateTime expiraEn;
        private int intentos;

        private CodigoPendiente(String codigo, LocalDateTime expiraEn) {
            this.codigo = codigo;
            this.expiraEn = expiraEn;
        }

        private String getCodigo() {
            return codigo;
        }

        private LocalDateTime getExpiraEn() {
            return expiraEn;
        }

        private int getIntentos() {
            return intentos;
        }

        private boolean expirado() {
            return LocalDateTime.now().isAfter(expiraEn);
        }

        private void registrarIntento() {
            this.intentos++;
        }
    }
}
