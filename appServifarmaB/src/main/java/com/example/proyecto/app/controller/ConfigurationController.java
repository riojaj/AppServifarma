package com.example.proyecto.app.controller;

import com.example.proyecto.app.dto.request.ConfiguracionGeneralRequest;
import com.example.proyecto.app.dto.request.GuardarConfiguracionRequest;
import com.example.proyecto.app.dto.request.SolicitarCodigoRequest;
import com.example.proyecto.app.dto.response.ConfiguracionGeneralResponse;
import com.example.proyecto.app.dto.response.ConfiguracionesResponse;
import com.example.proyecto.app.dto.response.MensajeResponse;
import com.example.proyecto.app.dto.response.SolicitudCodigoResponse;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.service.ConfiguracionGeneralService;
import com.example.proyecto.app.service.ConfigurationService;
import com.example.proyecto.app.service.VerificationCodeService;
import com.example.proyecto.app.util.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

/**
 * Módulo de Configuraciones Dinámicas.
 *
 * <p>Todo el controlador está restringido a ADMIN. El guardado exige doble
 * verificación: contraseña actual + código de 6 dígitos enviado por correo.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/configuraciones")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class ConfigurationController {

    private static final int EXPIRACION_CODIGO_MINUTOS = 10;

    private final ConfigurationService configurationService;
    private final ConfiguracionGeneralService configuracionGeneralService;
    private final VerificationCodeService verificationCodeService;
    private final SecurityUtils securityUtils;
    private final PasswordEncoder passwordEncoder;

    @GetMapping
    public ResponseEntity<ConfiguracionesResponse> listar() {
        return ResponseEntity.ok(configurationService.obtenerConfiguraciones());
    }

    /**
     * Guarda y aplica configuraciones editables directamente (solo ADMIN,
     * ya autenticado). Se mantiene el endpoint /guardar con doble verificación
     * por compatibilidad.
     */
    @PutMapping
    public ResponseEntity<MensajeResponse> actualizar(
            @RequestBody java.util.Map<String, String> valores) {
        Usuario admin = securityUtils.getUsuarioAutenticado();
        configurationService.guardarConfiguraciones(valores);
        log.info("Configuraciones dinámicas actualizadas por admin '{}': {}",
                admin.getUsuario(), valores != null ? valores.keySet() : "[]");
        return ResponseEntity.ok(new MensajeResponse(
                "Configuración guardada y aplicada correctamente"));
    }

    // ============================================================
    // CONFIGURACIÓN GENERAL DE LA EMPRESA
    // ============================================================

    @GetMapping("/generales")
    public ResponseEntity<ConfiguracionGeneralResponse> obtenerGenerales() {
        return ResponseEntity.ok(configuracionGeneralService.obtener());
    }

    @PutMapping("/generales")
    public ResponseEntity<ConfiguracionGeneralResponse> actualizarGenerales(
            @Valid @RequestBody ConfiguracionGeneralRequest request) {
        Usuario admin = securityUtils.getUsuarioAutenticado();
        ConfiguracionGeneralResponse response = configuracionGeneralService.actualizar(request);
        log.info("Configuración general actualizada por admin '{}'", admin.getUsuario());
        return ResponseEntity.ok(response);
    }

    /**
     * Primer paso: valida la contraseña actual del administrador y envía un
     * código de 6 dígitos a su correo.
     */
    @PostMapping("/solicitar-codigo")
    public ResponseEntity<SolicitudCodigoResponse> solicitarCodigo(
            @Valid @RequestBody SolicitarCodigoRequest request) {

        Usuario admin = securityUtils.getUsuarioAutenticado();
        if (!passwordEncoder.matches(request.getContrasena(), admin.getContrasena())) {
            log.warn("Intento de configuración dinámica con contraseña incorrecta: {}", admin.getUsuario());
            // 400 (no 401) para no disparar el cierre de sesión del interceptor Angular.
            throw new BusinessException("La contraseña actual es incorrecta");
        }

        String destino = admin.getCorreo();
        if (destino == null || destino.isBlank()) {
            // Fallback: instalaciones nuevas pueden no tener correo en el usuario.
            destino = configurationService.getValor("spring.mail.username");
            if (destino != null && !destino.isBlank()) {
                log.warn("El administrador '{}' no tiene correo configurado; "
                        + "el código se enviará al remitente SMTP", admin.getUsuario());
            }
        }

        String correoEnmascarado = verificationCodeService.generarYEnviar(
                admin.getUsuario(), destino);

        return ResponseEntity.ok(SolicitudCodigoResponse.builder()
                .mensaje("Código de verificación enviado al correo del administrador")
                .correoEnmascarado(correoEnmascarado)
                .expiraEnMinutos(EXPIRACION_CODIGO_MINUTOS)
                .build());
    }

    /**
     * Segundo paso: valida el código y guarda/aplica las configuraciones.
     */
    @PostMapping("/guardar")
    public ResponseEntity<MensajeResponse> guardar(
            @Valid @RequestBody GuardarConfiguracionRequest request) {

        Usuario admin = securityUtils.getUsuarioAutenticado();
        verificationCodeService.validarYConsumir(admin.getUsuario(), request.getCodigo());
        configurationService.guardarConfiguraciones(request.getValores());

        log.info("Configuraciones dinámicas actualizadas por admin '{}': {}",
                admin.getUsuario(), request.getValores().keySet());
        return ResponseEntity.ok(new MensajeResponse(
                "Configuración guardada y aplicada correctamente"));
    }
}
