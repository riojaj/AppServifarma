package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.response.CorreoColaResponse;
import com.example.proyecto.app.dto.response.CorreoDetalleResponse;
import com.example.proyecto.app.dto.response.CorreoIntentoResponse;
import com.example.proyecto.app.dto.response.CorreoPaginaResponse;
import com.example.proyecto.app.dto.response.CorreoResumenResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.CorreoCola;
import com.example.proyecto.app.entity.CorreoCola.EstadoCorreo;
import com.example.proyecto.app.entity.CorreoCola.TipoCorreo;
import com.example.proyecto.app.entity.CorreoIntento;
import com.example.proyecto.app.exception.MovimientoInvalidoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.repository.CorreoColaRepository;
import com.example.proyecto.app.repository.CorreoIntentoRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.CorreoAdminService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CorreoAdminServiceImpl implements CorreoAdminService {

    private static final int TAMANO_DEFECTO = 20;
    private static final int TAMANO_MAXIMO = 100;

    private final CorreoColaRepository correoColaRepository;
    private final CorreoIntentoRepository correoIntentoRepository;
    private final AuditoriaRegistroService auditoriaRegistroService;

    @Override
    @Transactional(readOnly = true)
    public CorreoPaginaResponse listar(EstadoCorreo estado, TipoCorreo tipo, LocalDate desde,
                                       LocalDate hasta, String destinatario, int pagina, int tamano) {
        int paginaSegura = Math.max(pagina, 0);
        int tamanoSeguro = tamano <= 0 ? TAMANO_DEFECTO : Math.min(tamano, TAMANO_MAXIMO);
        final LocalDateTime desdeFiltro = desde != null ? desde.atStartOfDay() : null;
        final LocalDateTime hastaFiltro = hasta != null ? hasta.plusDays(1).atStartOfDay() : null;
        final String destinatarioFiltro = destinatario != null && !destinatario.isBlank()
                ? destinatario.trim().toLowerCase() : null;

        Specification<CorreoCola> filtro = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (estado != null) {
                predicates.add(cb.equal(root.get("estado"), estado));
            }
            if (tipo != null) {
                predicates.add(cb.equal(root.get("tipo"), tipo));
            }
            if (desdeFiltro != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("fechaCreacion"), desdeFiltro));
            }
            if (hastaFiltro != null) {
                predicates.add(cb.lessThan(root.get("fechaCreacion"), hastaFiltro));
            }
            if (destinatarioFiltro != null) {
                predicates.add(cb.like(cb.lower(root.<String>get("destinatario")),
                        "%" + destinatarioFiltro + "%"));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<CorreoCola> resultado = correoColaRepository.findAll(filtro,
                PageRequest.of(paginaSegura, tamanoSeguro,
                        Sort.by(Sort.Direction.DESC, "fechaCreacion")));

        List<CorreoColaResponse> contenido = resultado.getContent().stream()
                .map(this::aResumen)
                .toList();

        return CorreoPaginaResponse.builder()
                .contenido(contenido)
                .totalRegistros(resultado.getTotalElements())
                .pagina(resultado.getNumber())
                .tamano(resultado.getSize())
                .totalPaginas(resultado.getTotalPages())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CorreoDetalleResponse detalle(Long id) {
        CorreoCola correo = correoColaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Correo no encontrado con ID: " + id));
        List<CorreoIntentoResponse> intentos = correoIntentoRepository
                .findByCorreoIdOrderByFechaIntentoDesc(id).stream()
                .map(this::aIntento)
                .toList();
        return CorreoDetalleResponse.builder()
                .correo(aResumen(correo))
                .cuerpoHtml(correo.getCuerpoHtml())
                .cuerpoTexto(correo.getCuerpoTexto())
                .tieneAdjunto(correo.getAdjuntoNombre() != null && !correo.getAdjuntoNombre().isBlank())
                .intentos(intentos)
                .build();
    }

    @Override
    @Transactional
    public CorreoColaResponse reintentar(Long id) {
        CorreoCola correo = correoColaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Correo no encontrado con ID: " + id));
        if (correo.getEstado() != EstadoCorreo.FALLIDO
                && correo.getEstado() != EstadoCorreo.EN_ESPERA_CONEXION) {
            throw new MovimientoInvalidoException(
                    "Solo se pueden reintentar correos FALLIDO o EN_ESPERA_CONEXION");
        }
        int actualizados = correoColaRepository.reprogramarReintento(id, EstadoCorreo.PENDIENTE,
                EstadoCorreo.FALLIDO, EstadoCorreo.EN_ESPERA_CONEXION, LocalDateTime.now());
        if (actualizados == 0) {
            throw new MovimientoInvalidoException(
                    "El correo cambió de estado y ya no puede reintentarse");
        }
        correo = correoColaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Correo no encontrado con ID: " + id));

        auditoriaRegistroService.registrar(AuditoriaEvento.Accion.CORREO_REINTENTO,
                "CORREOS", "Reintento manual de correo " + id, null,
                correo.getEstado().name(), "CORREO:" + id);
        log.info("Correo {} reprogramado manualmente para reintento", id);
        return aResumen(correo);
    }

    @Override
    @Transactional
    public CorreoColaResponse cancelar(Long id) {
        CorreoCola correo = correoColaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Correo no encontrado con ID: " + id));
        if (correo.getEstado() != EstadoCorreo.PENDIENTE) {
            throw new MovimientoInvalidoException("Solo se pueden cancelar correos PENDIENTE");
        }
        int actualizados = correoColaRepository.cancelarPendiente(id, EstadoCorreo.CANCELADO,
                EstadoCorreo.PENDIENTE);
        if (actualizados == 0) {
            throw new MovimientoInvalidoException(
                    "El correo cambió de estado y ya no puede cancelarse");
        }
        correo = correoColaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Correo no encontrado con ID: " + id));

        auditoriaRegistroService.registrar(AuditoriaEvento.Accion.CORREO_CANCELADO,
                "CORREOS", "Cancelación manual de correo " + id, null,
                correo.getEstado().name(), "CORREO:" + id);
        log.info("Correo {} cancelado manualmente", id);
        return aResumen(correo);
    }

    @Override
    @Transactional(readOnly = true)
    public CorreoResumenResponse resumen() {
        CorreoResumenResponse respuesta = CorreoResumenResponse.builder().build();
        for (Object[] fila : correoColaRepository.contarPorEstado()) {
            EstadoCorreo estado = (EstadoCorreo) fila[0];
            long cantidad = ((Number) fila[1]).longValue();
            switch (estado) {
                case PENDIENTE -> respuesta.setPendiente(cantidad);
                case ENVIANDO -> respuesta.setEnviando(cantidad);
                case ENVIADO -> respuesta.setEnviado(cantidad);
                case EN_ESPERA_CONEXION -> respuesta.setEnEsperaConexion(cantidad);
                case FALLIDO -> respuesta.setFallido(cantidad);
                case CANCELADO -> respuesta.setCancelado(cantidad);
                default -> log.debug("Estado de correo sin mapear en el resumen: {}", estado);
            }
            respuesta.setTotal(respuesta.getTotal() + cantidad);
        }
        return respuesta;
    }

    private CorreoColaResponse aResumen(CorreoCola correo) {
        return CorreoColaResponse.builder()
                .id(correo.getId())
                .tipo(correo.getTipo())
                .destinatario(correo.getDestinatario())
                .asunto(correo.getAsunto())
                .estado(correo.getEstado())
                .intentos(correo.getIntentos())
                .proximoIntento(correo.getProximoIntento())
                .ultimoError(correo.getUltimoError())
                .claveIdempotencia(correo.getClaveIdempotencia())
                .referencia(correo.getReferencia())
                .adjuntoNombre(correo.getAdjuntoNombre())
                .usuarioId(correo.getUsuarioId())
                .usuarioNombre(correo.getUsuarioNombre())
                .fechaCreacion(correo.getFechaCreacion())
                .fechaEnvio(correo.getFechaEnvio())
                .fechaUltimoIntento(correo.getFechaUltimoIntento())
                .build();
    }

    private CorreoIntentoResponse aIntento(CorreoIntento intento) {
        return CorreoIntentoResponse.builder()
                .id(intento.getId())
                .fechaIntento(intento.getFechaIntento())
                .resultado(intento.getResultado())
                .causa(intento.getCausa())
                .build();
    }
}
