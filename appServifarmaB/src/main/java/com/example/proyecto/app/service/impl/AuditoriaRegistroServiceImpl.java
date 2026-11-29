package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.response.AuditoriaEventoResponse;
import com.example.proyecto.app.dto.response.AuditoriaPaginaResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.mapper.AuditoriaEventoMapper;
import com.example.proyecto.app.repository.AuditoriaEventoRepository;
import com.example.proyecto.app.repository.ParametroSistemaRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.util.SecurityUtils;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditoriaRegistroServiceImpl implements AuditoriaRegistroService {

    private static final int TAMANO_DEFECTO = 20;
    private static final int TAMANO_MAXIMO = 100;
    private static final int ANIOS_RETENCION_DEFECTO = 5;
    private static final String CLAVE_RETENCION = "auditoria_retencion_anios";

    private final AuditoriaEventoRepository auditoriaRepository;
    private final ParametroSistemaRepository parametroSistemaRepository;
    private final AuditoriaEventoMapper auditoriaEventoMapper;
    private final SecurityUtils securityUtils;

    @Override
    @Transactional
    public void registrar(AuditoriaEvento.Accion accion, String modulo, String descripcion,
                          String valorAnterior, String valorNuevo, String referencia) {
        Integer usuarioId = null;
        String usuarioNombre = "SISTEMA";
        try {
            Usuario usuario = securityUtils.getUsuarioAutenticado();
            if (usuario != null) {
                usuarioId = usuario.getId();
                usuarioNombre = usuario.getUsuario();
            }
        } catch (Exception e) {
            log.debug("No se pudo resolver el usuario autenticado para la auditoría: {}", e.getMessage());
        }
        guardar(usuarioId, usuarioNombre, accion, modulo, descripcion, valorAnterior, valorNuevo, referencia);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarEventoAutenticacion(Integer usuarioId, String usuarioNombre,
                                             AuditoriaEvento.Accion accion, String modulo,
                                             String descripcion, String valorAnterior, String valorNuevo) {
        guardar(usuarioId, usuarioNombre != null ? usuarioNombre : "DESCONOCIDO",
                accion, modulo, descripcion, valorAnterior, valorNuevo, null);
    }

    @Override
    @Transactional(readOnly = true)
    public AuditoriaPaginaResponse consultar(Integer usuarioId, AuditoriaEvento.Accion accion,
                                             LocalDateTime inicio, LocalDateTime fin,
                                             int pagina, int tamano) {
        LocalDateTime hasta = fin != null ? fin : LocalDateTime.now();
        LocalDateTime desde = inicio != null ? inicio : hasta.minusDays(30);
        if (desde.isAfter(hasta)) {
            LocalDateTime temporal = desde;
            desde = hasta;
            hasta = temporal;
        }

        int paginaSegura = Math.max(pagina, 0);
        int tamanoSeguro = tamano <= 0 ? TAMANO_DEFECTO : Math.min(tamano, TAMANO_MAXIMO);

        final LocalDateTime desdeFiltro = desde;
        final LocalDateTime hastaFiltro = hasta;
        Specification<AuditoriaEvento> filtro = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.between(root.get("fechaHora"), desdeFiltro, hastaFiltro));
            if (usuarioId != null) {
                predicates.add(cb.equal(root.get("usuarioId"), usuarioId));
            }
            if (accion != null) {
                predicates.add(cb.equal(root.get("accion"), accion));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<AuditoriaEvento> resultado = auditoriaRepository.findAll(filtro,
                PageRequest.of(paginaSegura, tamanoSeguro, Sort.by(Sort.Direction.DESC, "fechaHora")));

        List<AuditoriaEventoResponse> contenido = auditoriaEventoMapper.toResponseList(resultado.getContent());

        return AuditoriaPaginaResponse.builder()
                .contenido(contenido)
                .totalRegistros(resultado.getTotalElements())
                .pagina(resultado.getNumber())
                .tamano(resultado.getSize())
                .totalPaginas(resultado.getTotalPages())
                .aniosRetencion(obtenerAniosRetencion())
                .build();
    }

    @Override
    public int obtenerAniosRetencion() {
        return parametroSistemaRepository.findValorByClave(CLAVE_RETENCION)
                .map(this::parsearAnios)
                .orElse(ANIOS_RETENCION_DEFECTO);
    }

    @Override
    @Transactional
    public int purgarRegistrosExpirados() {
        int anios = obtenerAniosRetencion();
        LocalDateTime limite = LocalDateTime.now().minusYears(anios);
        int eliminados = auditoriaRepository.purgarAnteriores(limite);
        if (eliminados > 0) {
            log.info("Retención de auditoría: {} registros anteriores a {} eliminados", eliminados, limite);
        }
        return eliminados;
    }

    private void guardar(Integer usuarioId, String usuarioNombre, AuditoriaEvento.Accion accion,
                         String modulo, String descripcion, String valorAnterior,
                         String valorNuevo, String referencia) {
        if (accion == null) {
            log.warn("Evento de auditoría sin acción; se omite el registro");
            return;
        }
        try {
            HttpServletRequest request = currentRequest();
            AuditoriaEvento evento = AuditoriaEvento.builder()
                    .usuarioId(usuarioId)
                    .usuarioNombre(truncar(usuarioNombre, 100))
                    .fechaHora(LocalDateTime.now())
                    .ip(truncar(obtenerIp(request), 45))
                    .dispositivo(truncar(obtenerDispositivo(request), 255))
                    .modulo(truncar(modulo, 50))
                    .accion(accion)
                    .descripcion(truncar(descripcion, 500))
                    .valorAnterior(valorAnterior)
                    .valorNuevo(valorNuevo)
                    .referencia(truncar(referencia, 100))
                    .build();
            auditoriaRepository.save(evento);
        } catch (Exception e) {
            log.error("No se pudo registrar el evento de auditoría [{}]: {}", accion, e.getMessage());
        }
    }

    private int parsearAnios(String valor) {
        try {
            int anios = Integer.parseInt(valor.trim());
            return anios > 0 ? anios : ANIOS_RETENCION_DEFECTO;
        } catch (NumberFormatException e) {
            log.warn("Valor inválido para '{}': {}. Se usan {} años por defecto",
                    CLAVE_RETENCION, valor, ANIOS_RETENCION_DEFECTO);
            return ANIOS_RETENCION_DEFECTO;
        }
    }

    private HttpServletRequest currentRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            return servletAttributes.getRequest();
        }
        return null;
    }

    private String obtenerIp(HttpServletRequest request) {
        if (request == null) {
            return "0.0.0.0";
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String remote = request.getRemoteAddr();
        return (remote != null && !remote.isBlank()) ? remote : "0.0.0.0";
    }

    private String obtenerDispositivo(HttpServletRequest request) {
        if (request == null) {
            return "Desconocido";
        }
        String userAgent = request.getHeader("User-Agent");
        return (userAgent != null && !userAgent.isBlank()) ? userAgent : "Desconocido";
    }

    private String truncar(String valor, int maximo) {
        if (valor == null) {
            return null;
        }
        return valor.length() > maximo ? valor.substring(0, maximo) : valor;
    }
}
