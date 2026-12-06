package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.entity.Alerta;
import com.example.proyecto.app.entity.ComprobanteElectronico;
import com.example.proyecto.app.repository.AlertaRepository;
import com.example.proyecto.app.repository.ComprobanteElectronicoRepository;
import com.example.proyecto.app.service.ParametroSistemaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Alertas RF06 relacionadas con comprobantes electrónicos (RF33, parte 2).
 * Todas las claves son idempotentes para no duplicar alertas del mismo
 * comprobante mientras la alerta siga activa.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComprobanteAlertaService {

    private static final ZoneId ZONA = ZoneId.of("America/Lima");
    private static final String CLAVE_HORAS = "comprobante_alerta_pendiente_horas";
    private static final int HORAS_DEFECTO = 24;
    private static final int HORAS_ALTA = 72;
    private static final String RESUELTO_POR_SISTEMA = "sistema";

    private static final List<Alerta.EstadoAlerta> ESTADOS_ACTIVOS =
            List.of(Alerta.EstadoAlerta.nueva, Alerta.EstadoAlerta.leida);
    private static final List<Alerta.TipoAlerta> TIPOS_COMPROBANTE = List.of(
            Alerta.TipoAlerta.COMPROBANTE_RECHAZADO,
            Alerta.TipoAlerta.COMPROBANTE_ERROR_CONFIGURACION,
            Alerta.TipoAlerta.COMPROBANTE_PENDIENTE_ANTIGUO);

    private final AlertaRepository alertaRepository;
    private final AlertaRegistroHelper alertaRegistroHelper;
    private final ComprobanteElectronicoRepository comprobanteRepository;
    private final ParametroSistemaService parametroSistemaService;

    public void registrarRechazo(ComprobanteElectronico comprobante) {
        Integer referencia = referencia(comprobante.getId());
        String clave = clave(Alerta.TipoAlerta.COMPROBANTE_RECHAZADO, referencia);
        String mensaje = "El comprobante " + comprobante.getNumeroCompleto()
                + " fue rechazado por el proveedor"
                + (comprobante.getCodigoRespuesta() == null ? "" : " con código "
                + comprobante.getCodigoRespuesta())
                + ". Revise la respuesta y, si corresponde, corrija los datos del cliente.";
        crearOActualizar(Alerta.TipoAlerta.COMPROBANTE_RECHAZADO, Alerta.Severidad.ALTA,
                "Comprobante rechazado: " + comprobante.getNumeroCompleto(),
                mensaje, referencia, null, clave);
    }

    public void registrarErrorConfiguracion(ComprobanteElectronico comprobante, String detalle) {
        Integer referencia = referencia(comprobante.getId());
        String clave = clave(Alerta.TipoAlerta.COMPROBANTE_ERROR_CONFIGURACION, referencia);
        String mensaje = "No se pudo enviar el comprobante " + comprobante.getNumeroCompleto()
                + " por un problema de autenticación o configuración. " + detalle;
        crearOActualizar(Alerta.TipoAlerta.COMPROBANTE_ERROR_CONFIGURACION, Alerta.Severidad.ALTA,
                "Revisar configuración de facturación electrónica",
                mensaje, referencia, null, clave);
    }

    /**
     * Crea o escala la alerta de comprobantes pendientes más antiguos que el
     * umbral configurado (24 h por defecto). A las 72 h pasa a severidad ALTA.
     */
    @Transactional
    public void evaluarPendientesAntiguos() {
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        int horas = Math.max(1, parametroInt(CLAVE_HORAS, HORAS_DEFECTO));
        LocalDateTime corte = ahora.minusHours(horas);

        List<ComprobanteElectronico> pendientes = comprobanteRepository
                .findByEstadoAndFechaEmisionBefore(ComprobanteElectronico.EstadoComprobante.PENDIENTE, corte);
        Set<Integer> vigentes = new HashSet<>();
        int creadas = 0;
        int actualizadas = 0;

        for (ComprobanteElectronico comprobante : pendientes) {
            Integer referencia = referencia(comprobante.getId());
            if (referencia == null) {
                continue;
            }
            vigentes.add(referencia);
            long horasPendiente = comprobante.getFechaEmision() == null
                    ? horas : ChronoUnit.HOURS.between(comprobante.getFechaEmision(), ahora);
            Alerta.Severidad severidad = horasPendiente >= HORAS_ALTA
                    ? Alerta.Severidad.ALTA : Alerta.Severidad.MEDIA;
            String clave = clave(Alerta.TipoAlerta.COMPROBANTE_PENDIENTE_ANTIGUO, referencia);
            String titulo = "Comprobante pendiente hace más de " + horas + " horas";
            String mensaje = "El comprobante " + comprobante.getNumeroCompleto()
                    + " lleva " + Math.max(horasPendiente, horas)
                    + " horas pendiente de envío/aceptación. Estado de envío: "
                    + comprobante.getEstadoEnvio() + ".";

            Optional<Alerta> existente = alertaRepository.findByClaveActiva(clave);
            if (existente.isPresent()) {
                Alerta alerta = existente.get();
                boolean escalar = severidad.ordinal() > (alerta.getSeveridad() == null
                        ? -1 : alerta.getSeveridad().ordinal());
                boolean cambioTexto = !titulo.equals(alerta.getTitulo())
                        || !mensaje.equals(alerta.getMensaje());
                if (escalar || cambioTexto) {
                    alerta.setSeveridad(escalar ? severidad : alerta.getSeveridad());
                    alerta.setTitulo(truncar(titulo, 200));
                    alerta.setMensaje(truncar(mensaje, 500));
                    alerta.setUmbral(horas);
                    if (escalar) {
                        alerta.setEstado(Alerta.EstadoAlerta.nueva);
                        alerta.setFechaLectura(null);
                    }
                    alertaRepository.save(alerta);
                    actualizadas++;
                }
            } else if (crearOActualizar(Alerta.TipoAlerta.COMPROBANTE_PENDIENTE_ANTIGUO, severidad,
                    titulo, mensaje, referencia, horas, clave)) {
                creadas++;
            }
        }

        int resueltas = 0;
        for (Alerta alerta : alertaRepository.findByEstadoInAndTipoIn(
                ESTADOS_ACTIVOS, List.of(Alerta.TipoAlerta.COMPROBANTE_PENDIENTE_ANTIGUO))) {
            if (alerta.getReferencia() == null || vigentes.contains(alerta.getReferencia())) {
                continue;
            }
            resolverSistema(alerta, ahora);
            resueltas++;
        }

        log.info("Alertas de comprobantes: {} pendientes antiguos, {} creadas, {} actualizadas, {} resueltas",
                pendientes.size(), creadas, actualizadas, resueltas);
    }

    /**
     * Al aceptarse un comprobante se resuelven sus alertas activas.
     */
    @Transactional
    public void resolverAlertas(ComprobanteElectronico comprobante) {
        Integer referencia = referencia(comprobante.getId());
        if (referencia == null) {
            return;
        }
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        for (Alerta alerta : alertaRepository.findByEstadoInAndTipoIn(ESTADOS_ACTIVOS, TIPOS_COMPROBANTE)) {
            if (referencia.equals(alerta.getReferencia())) {
                resolverSistema(alerta, ahora);
            }
        }
    }

    private boolean crearOActualizar(Alerta.TipoAlerta tipo, Alerta.Severidad severidad, String titulo,
                                     String mensaje, Integer referencia, Integer umbral, String clave) {
        Optional<Alerta> existente = alertaRepository.findByClaveActiva(clave);
        if (existente.isPresent()) {
            Alerta alerta = existente.get();
            alerta.setSeveridad(severidad);
            alerta.setTitulo(truncar(titulo, 200));
            alerta.setMensaje(truncar(mensaje, 500));
            alerta.setUmbral(umbral);
            alertaRepository.save(alerta);
            return false;
        }
        Alerta alerta = Alerta.builder()
                .tipo(tipo)
                .severidad(severidad)
                .estado(Alerta.EstadoAlerta.nueva)
                .titulo(truncar(titulo, 200))
                .mensaje(truncar(mensaje, 500))
                .referencia(referencia)
                .umbral(umbral)
                .claveActiva(clave)
                .fechaCreacion(LocalDateTime.now(ZONA))
                .build();
        return alertaRegistroHelper.crear(alerta);
    }

    private void resolverSistema(Alerta alerta, LocalDateTime ahora) {
        alerta.setEstado(Alerta.EstadoAlerta.resuelta);
        alerta.setFechaResolucion(ahora);
        alerta.setResueltoPor(RESUELTO_POR_SISTEMA);
        alerta.setClaveActiva(null);
        alertaRepository.save(alerta);
    }

    private String clave(Alerta.TipoAlerta tipo, Integer referencia) {
        return tipo.name() + "|" + (referencia == null ? "-" : referencia);
    }

    private Integer referencia(Long id) {
        if (id == null || id > Integer.MAX_VALUE) {
            return null;
        }
        return id.intValue();
    }

    private int parametroInt(String clave, int porDefecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        if (valor == null || valor.isBlank()) {
            return porDefecto;
        }
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            log.warn("Valor inválido para '{}': {}. Se usa {} por defecto", clave, valor, porDefecto);
            return porDefecto;
        }
    }

    private String truncar(String valor, int maximo) {
        if (valor == null) {
            return null;
        }
        return valor.length() > maximo ? valor.substring(0, maximo) : valor;
    }
}
