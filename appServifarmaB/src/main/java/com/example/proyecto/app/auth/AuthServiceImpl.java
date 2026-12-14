package com.example.proyecto.app.auth;

import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.SesionUsuario;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.repository.SesionUsuarioRepository;
import com.example.proyecto.app.repository.UsuarioRepository;
import com.example.proyecto.app.security.JwtUtil;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ConfiguracionService;
import com.example.proyecto.app.util.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final SesionUsuarioRepository sesionRepository; // ⬅️ Nuevo
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final SecurityUtils securityUtils;
    private final ConfiguracionService configuracionService;

    @Override
    @Transactional  // ⬅️ CAMBIADO: quitamos readOnly para poder guardar
    public AuthResponse autenticar(LoginRequest request) {
        log.debug("Intento de autenticación para usuario: {}", request.getUsuario());

        // 1. Buscar usuario
        Usuario usuario = usuarioRepository.findByUsuario(request.getUsuario()).orElse(null);
        if (usuario == null) {
            log.warn("Usuario no encontrado: {}", request.getUsuario());
            registrarLoginFallido(null, request.getUsuario(), "Usuario no encontrado");
            throw new AuthException("Usuario o contraseña incorrectos");
        }

        // 2. Verificar activo
        if (!usuario.getActivo()) {
            log.warn("Usuario inactivo: {}", request.getUsuario());
            registrarLoginFallido(usuario.getId(), usuario.getUsuario(), "Usuario inactivo");
            throw new AuthException("Usuario inactivo. Contacte al administrador.");
        }

        // 3. Verificar contraseña
        if (!passwordEncoder.matches(request.getContrasena(), usuario.getContrasena())) {
            log.warn("Contraseña incorrecta para usuario: {}", request.getUsuario());
            registrarLoginFallido(usuario.getId(), usuario.getUsuario(), "Contraseña incorrecta");
            throw new AuthException("Usuario o contraseña incorrectos");
        }

        // 4. Generar token (expiración dinámica desde jwt.expiration)
        String token = jwtUtil.generateToken(usuario.getUsuario(), usuario.getId());

        // 🔥 5. Obtener IP y dispositivo de la petición
        HttpServletRequest servletRequest = ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getRequest();
        String ip = servletRequest.getRemoteAddr();
        String userAgent = servletRequest.getHeader("User-Agent");
        if (userAgent != null && userAgent.length() > 255) {
            userAgent = userAgent.substring(0, 255); // Cortar si es muy largo
        }

        // 🔥 6. Guardar sesión en la tabla
        SesionUsuario sesion = SesionUsuario.builder()
                .token(token)
                .activa(true)
                .ip(ip != null ? ip : "0.0.0.0")
                .dispositivo(userAgent != null ? userAgent : "Desconocido")
                .fechaInicio(LocalDateTime.now())
                .fechaExpiracion(LocalDateTime.now().plus(Duration.ofMillis(jwtUtil.getExpirationMillis())))
                .ultimaActividad(LocalDateTime.now())
                .usuario(usuario)
                .build();
        sesionRepository.save(sesion);

        log.info("✅ Autenticación exitosa para usuario: {} (sesión ID: {})", 
                  request.getUsuario(), sesion.getId());

        try {
            auditoriaRegistroService.registrarEventoAutenticacion(
                    usuario.getId(), usuario.getUsuario(), AuditoriaEvento.Accion.LOGIN_EXITOSO,
                    "AUTENTICACION", "Inicio de sesión exitoso", null,
                    "rol=" + usuario.getRol().getNombre().toUpperCase());
        } catch (Exception e) {
            log.error("Error al registrar auditoría de login exitoso: {}", e.getMessage());
        }

        // 7. Construir respuesta
        Integer minutosInactividad = configuracionService.getValorInteger("tiempo_inactividad_minutos");
        if (minutosInactividad == null || minutosInactividad <= 0) {
            minutosInactividad = 30;
        }

        return AuthResponse.builder()
                .id(usuario.getId())
                .token(token)
                .refreshToken(null)
                .usuario(usuario.getUsuario())
                .nombreCompleto(usuario.getNombreCompleto())
                .rol(usuario.getRol().getNombre().toUpperCase())
                .tiempoInactividadMinutos(minutosInactividad)
                .build();
    }

    @Override
    public AuthResponse refrescarToken(String refreshToken) {
        log.warn("Intento de refresco de token no implementado");
        throw new UnsupportedOperationException("Refresh token aún no implementado");
    }

    @Override
    @Transactional
    public void cambiarContrasena(ChangePasswordRequest request, String nombreUsuario) {
        log.debug("Solicitud de cambio de contraseña para usuario: {}", nombreUsuario);

        Usuario usuario = usuarioRepository.findByUsuario(nombreUsuario)
                .orElseThrow(() -> {
                    log.warn("Usuario no encontrado para cambio de contraseña: {}", nombreUsuario);
                    return new AuthException("Usuario no encontrado");
                });

        if (!passwordEncoder.matches(request.getContrasenaActual(), usuario.getContrasena())) {
            log.warn("Contraseña actual incorrecta para usuario: {}", nombreUsuario);
            throw new AuthException("La contraseña actual es incorrecta");
        }

        if (!request.getNuevaContrasena().equals(request.getConfirmacionContrasena())) {
            log.warn("Nueva contraseña y confirmación no coinciden para usuario: {}", nombreUsuario);
            throw new AuthException("La nueva contraseña y la confirmación no coinciden");
        }

        if (request.getNuevaContrasena().length() < 6) {
            log.warn("Nueva contraseña muy corta para usuario: {}", nombreUsuario);
            throw new AuthException("La nueva contraseña debe tener al menos 6 caracteres");
        }

        usuario.setContrasena(passwordEncoder.encode(request.getNuevaContrasena()));
        usuarioRepository.save(usuario);
        log.info("Contraseña actualizada exitosamente para usuario: {}", nombreUsuario);
    }

    @Override
    @Transactional  // ⬅️ Agregamos @Transactional para que guarde en BD
    public void cerrarSesion(String token) {
        log.debug("Cierre de sesión solicitado para token: {}", 
                  token != null ? token.substring(0, Math.min(token.length(), 10)) + "..." : "null");

        if (token != null && !token.trim().isEmpty()) {
            // 🔥 Invalidar la sesión en la base de datos
            sesionRepository.invalidarSesionPorToken(token);
            log.info("✅ Sesión invalidada correctamente para token: {}", 
                     token.substring(0, Math.min(token.length(), 10)) + "...");

            try {
                Usuario usuario = securityUtils.getUsuarioAutenticado();
                auditoriaRegistroService.registrarEventoAutenticacion(
                        usuario.getId(), usuario.getUsuario(), AuditoriaEvento.Accion.LOGOUT,
                        "AUTENTICACION", "Cierre de sesión", null, null);
            } catch (Exception e) {
                log.debug("No se pudo registrar la auditoría de cierre de sesión: {}", e.getMessage());
            }
        } else {
            log.warn("⚠️ Token nulo o vacío al intentar cerrar sesión");
        }
    }

    private void registrarLoginFallido(Integer usuarioId, String usuarioNombre, String motivo) {
        try {
            auditoriaRegistroService.registrarEventoAutenticacion(
                    usuarioId, usuarioNombre, AuditoriaEvento.Accion.LOGIN_FALLIDO,
                    "AUTENTICACION", motivo, null, null);
        } catch (Exception e) {
            log.error("Error al registrar auditoría de login fallido: {}", e.getMessage());
        }
    }
}