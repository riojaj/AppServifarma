package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.response.AlertaResponse;
import com.example.proyecto.app.dto.response.AlertasPaginaResponse;
import com.example.proyecto.app.dto.response.AlertasResumenResponse;
import com.example.proyecto.app.dto.response.IntegridadUbicacionResponse;
import com.example.proyecto.app.entity.Alerta;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Caja;
import com.example.proyecto.app.entity.SugerenciaReposicion;
import com.example.proyecto.app.entity.TransferenciaStock;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.PermisoDenegadoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.repository.AlertaRepository;
import com.example.proyecto.app.repository.CajaRepository;
import com.example.proyecto.app.repository.LoteRepository;
import com.example.proyecto.app.repository.ProductoRepository;
import com.example.proyecto.app.repository.SugerenciaReposicionRepository;
import com.example.proyecto.app.repository.TransferenciaStockRepository;
import com.example.proyecto.app.service.AlertaService;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.service.UbicacionService;
import com.example.proyecto.app.util.SecurityUtils;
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
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class AlertaServiceImpl implements AlertaService {

    private static final ZoneId ZONA = ZoneId.of("America/Lima");
    private static final String MODULO = "ALERTAS";
    private static final String RESUELTO_POR_SISTEMA = "sistema";

    private static final String CLAVE_DIAS_BAJA = "alerta_vencimiento_dias_baja";
    private static final String CLAVE_DIAS_MEDIA = "alerta_vencimiento_dias_media";
    private static final String CLAVE_DIAS_ALTA = "alerta_vencimiento_dias_alta";
    private static final String CLAVE_DUPLICADO_HORAS = "alerta_duplicado_horas";
    private static final String CLAVE_CAJA_HORAS = "alerta_caja_horas_abierta";
    private static final String CLAVE_TRANSFERENCIA_HORAS = "transferencia_alerta_horas";

    private static final int DEFECTO_DIAS_BAJA = 90;
    private static final int DEFECTO_DIAS_MEDIA = 60;
    private static final int DEFECTO_DIAS_ALTA = 30;
    private static final int DEFECTO_DUPLICADO_HORAS = 24;
    private static final int DEFECTO_CAJA_HORAS = 24;
    private static final int DEFECTO_TRANSFERENCIA_HORAS = 4;

    private static final List<Alerta.EstadoAlerta> ESTADOS_ACTIVOS =
            List.of(Alerta.EstadoAlerta.nueva, Alerta.EstadoAlerta.leida);

    private static final Set<Alerta.TipoAlerta> TIPOS_SOLO_ADMIN = Set.of(
            Alerta.TipoAlerta.SUGERENCIA_REPOSICION,
            Alerta.TipoAlerta.CAJA_ABIERTA_MAS_DE_24H,
            Alerta.TipoAlerta.INCONSISTENCIA_UBICACION,
            Alerta.TipoAlerta.TRANSFERENCIA_PENDIENTE);

    private static final Set<Alerta.TipoAlerta> TIPOS_OPERATIVOS = Set.of(
            Alerta.TipoAlerta.STOCK_BAJO,
            Alerta.TipoAlerta.CAJA_ABIERTA_MAS_DE_24H);

    private static final Set<Alerta.TipoAlerta> TIPOS_INVENTARIO = Set.of(
            Alerta.TipoAlerta.PROXIMO_VENCIMIENTO,
            Alerta.TipoAlerta.LOTE_VENCIDO,
            Alerta.TipoAlerta.SUGERENCIA_REPOSICION);

    private final AlertaRepository alertaRepository;
    private final AlertaRegistroHelper alertaRegistroHelper;
    private final ComprobanteAlertaService comprobanteAlertaService;
    private final ProductoRepository productoRepository;
    private final LoteRepository loteRepository;
    private final CajaRepository cajaRepository;
    private final SugerenciaReposicionRepository sugerenciaReposicionRepository;
    private final ParametroSistemaService parametroSistemaService;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final SecurityUtils securityUtils;
    private final UbicacionService ubicacionService;
    private final TransferenciaStockRepository transferenciaStockRepository;

    // ============================================================
    // DETECCIÓN AUTOMÁTICA
    // ============================================================

    @Override
    @Transactional
    public void detectarAlertasOperativas() {
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        int horasDuplicado = Math.max(0, parametroInt(CLAVE_DUPLICADO_HORAS, DEFECTO_DUPLICADO_HORAS));
        LocalDateTime corte = ahora.minusHours(horasDuplicado);

        List<Alerta> relevantes = alertaRepository.findActivasORecientes(ESTADOS_ACTIVOS, corte);
        Map<String, Alerta> activas = indexarActivas(relevantes);
        Set<String> recientes = clavesRecientes(relevantes, corte);
        Set<String> vigentes = new HashSet<>();

        int creadas = 0;
        int actualizadas = 0;

        for (Object[] fila : productoRepository.findProductosParaAlertaStockBajo()) {
            Integer productoId = ((Number) fila[0]).intValue();
            String nombre = (String) fila[1];
            int stock = ((Number) fila[2]).intValue();
            int stockMinimo = fila[3] == null ? 0 : ((Number) fila[3]).intValue();
            Alerta.Severidad severidad = stock <= 0
                    ? Alerta.Severidad.CRITICA
                    : Alerta.Severidad.ALTA;
            String clave = clave(Alerta.TipoAlerta.STOCK_BAJO, productoId, stockMinimo);
            vigentes.add(clave);

            Alerta activa = activas.get(clave);
            if (activa != null) {
                if (escalarStock(activa, severidad, nombre, stock, stockMinimo)) {
                    actualizadas++;
                }
                continue;
            }
            if (recientes.contains(clave)) {
                continue;
            }

            String titulo = stock <= 0 ? "Producto sin stock: " + nombre : "Stock bajo: " + nombre;
            String mensaje = stock <= 0
                    ? "El producto " + nombre + " no tiene stock disponible (mínimo " + stockMinimo + ")."
                    : "El producto " + nombre + " tiene " + stock
                            + " unidades y el mínimo configurado es " + stockMinimo + ".";
            if (crear(Alerta.TipoAlerta.STOCK_BAJO, severidad, titulo, mensaje,
                    productoId, stockMinimo, clave, ahora)) {
                creadas++;
            }
        }

        int horasCaja = Math.max(0, parametroInt(CLAVE_CAJA_HORAS, DEFECTO_CAJA_HORAS));
        LocalDateTime limiteCaja = ahora.minusHours(horasCaja);
        for (Integer cajaId : cajaRepository.findIdsAbiertasAntesDe(Caja.EstadoCaja.abierta, limiteCaja)) {
            String clave = clave(Alerta.TipoAlerta.CAJA_ABIERTA_MAS_DE_24H, cajaId, horasCaja);
            vigentes.add(clave);

            if (activas.containsKey(clave) || recientes.contains(clave)) {
                continue;
            }

            String titulo = "Caja abierta más de " + horasCaja + " horas";
            String mensaje = "La caja #" + cajaId + " sigue abierta después del límite configurado de "
                    + horasCaja + " horas.";
            if (crear(Alerta.TipoAlerta.CAJA_ABIERTA_MAS_DE_24H, Alerta.Severidad.ALTA,
                    titulo, mensaje, cajaId, horasCaja, clave, ahora)) {
                creadas++;
            }
        }

        int resueltas = resolverObsoletas(activas.values(), TIPOS_OPERATIVOS, vigentes, ahora);
        log.info("Detección operativa de alertas: {} creadas, {} actualizadas, {} resueltas",
                creadas, actualizadas, resueltas);
    }

    @Override
    @Transactional
    public void detectarAlertasInventario() {
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        LocalDate hoy = LocalDate.now(ZONA);
        int horasDuplicado = Math.max(0, parametroInt(CLAVE_DUPLICADO_HORAS, DEFECTO_DUPLICADO_HORAS));
        LocalDateTime corte = ahora.minusHours(horasDuplicado);

        List<Alerta> relevantes = alertaRepository.findActivasORecientes(ESTADOS_ACTIVOS, corte);
        Map<String, Alerta> activas = indexarActivas(relevantes);
        Set<String> recientes = clavesRecientes(relevantes, corte);
        Set<String> vigentes = new HashSet<>();

        int diasBaja = Math.max(0, parametroInt(CLAVE_DIAS_BAJA, DEFECTO_DIAS_BAJA));
        int diasMedia = Math.max(0, parametroInt(CLAVE_DIAS_MEDIA, DEFECTO_DIAS_MEDIA));
        int diasAlta = Math.max(0, parametroInt(CLAVE_DIAS_ALTA, DEFECTO_DIAS_ALTA));
        int diasMaximo = Math.max(diasBaja, Math.max(diasMedia, diasAlta));

        int creadas = 0;
        int actualizadas = 0;

        for (Object[] fila : loteRepository.findLotesProximosVencimientoConStock(hoy, hoy.plusDays(diasMaximo))) {
            Integer loteId = ((Number) fila[0]).intValue();
            String codigoLote = (String) fila[1];
            String nombreProducto = (String) fila[3];
            int cantidad = ((Number) fila[4]).intValue();
            LocalDate fechaVencimiento = (LocalDate) fila[5];
            long diasRestantes = ChronoUnit.DAYS.between(hoy, fechaVencimiento);

            Alerta.Severidad severidad;
            int umbral;
            if (diasRestantes <= diasAlta) {
                severidad = Alerta.Severidad.ALTA;
                umbral = diasAlta;
            } else if (diasRestantes <= diasMedia) {
                severidad = Alerta.Severidad.MEDIA;
                umbral = diasMedia;
            } else if (diasRestantes <= diasBaja) {
                severidad = Alerta.Severidad.BAJA;
                umbral = diasBaja;
            } else {
                continue;
            }

            String clave = clave(Alerta.TipoAlerta.PROXIMO_VENCIMIENTO, loteId, umbral);
            vigentes.add(clave);

            if (activas.containsKey(clave) || recientes.contains(clave)) {
                continue;
            }

            String titulo = "Lote próximo a vencer: " + nombreProducto;
            String mensaje = "El lote " + codigoLote + " del producto " + nombreProducto
                    + " vence el " + fechaVencimiento + " (quedan " + diasRestantes
                    + " días) y tiene " + cantidad + " unidades.";
            if (crear(Alerta.TipoAlerta.PROXIMO_VENCIMIENTO, severidad, titulo, mensaje,
                    loteId, umbral, clave, ahora)) {
                creadas++;
            }
        }

        for (Object[] fila : loteRepository.findLotesVencidosConStock(hoy)) {
            Integer loteId = ((Number) fila[0]).intValue();
            String codigoLote = (String) fila[1];
            String nombreProducto = (String) fila[3];
            int cantidad = ((Number) fila[4]).intValue();
            LocalDate fechaVencimiento = (LocalDate) fila[5];

            String clave = clave(Alerta.TipoAlerta.LOTE_VENCIDO, loteId, null);
            vigentes.add(clave);

            if (activas.containsKey(clave) || recientes.contains(clave)) {
                continue;
            }

            String titulo = "Lote vencido: " + nombreProducto;
            String mensaje = "El lote " + codigoLote + " del producto " + nombreProducto
                    + " venció el " + fechaVencimiento + " y aún tiene " + cantidad + " unidades.";
            if (crear(Alerta.TipoAlerta.LOTE_VENCIDO, Alerta.Severidad.CRITICA, titulo, mensaje,
                    loteId, null, clave, ahora)) {
                creadas++;
            }
        }

        long pendientes = sugerenciaReposicionRepository.countByEstado(
                SugerenciaReposicion.EstadoSugerencia.PENDIENTE);
        String claveSugerencia = clave(Alerta.TipoAlerta.SUGERENCIA_REPOSICION, null, null);
        if (pendientes > 0) {
            vigentes.add(claveSugerencia);
            String titulo = pendientes + " productos con sugerencia de reposición";
            String mensaje = "Existen " + pendientes
                    + " producto(s) con sugerencia de reposición pendiente (RF18).";

            Alerta activa = activas.get(claveSugerencia);
            if (activa != null) {
                if (!Objects.equals(activa.getTitulo(), titulo)
                        || !Objects.equals(activa.getMensaje(), mensaje)) {
                    activa.setTitulo(truncar(titulo, 200));
                    activa.setMensaje(truncar(mensaje, 500));
                    alertaRepository.save(activa);
                    actualizadas++;
                }
            } else if (!recientes.contains(claveSugerencia)
                    && crear(Alerta.TipoAlerta.SUGERENCIA_REPOSICION, Alerta.Severidad.MEDIA,
                    titulo, mensaje, null, null, claveSugerencia, ahora)) {
                creadas++;
            }
        }

        int resueltas = resolverObsoletas(activas.values(), TIPOS_INVENTARIO, vigentes, ahora);
        log.info("Detección de inventario de alertas: {} creadas, {} actualizadas, {} resueltas",
                creadas, actualizadas, resueltas);
    }

    @Override
    public void detectarAlertasComprobantes() {
        comprobanteAlertaService.evaluarPendientesAntiguos();
    }

    @Override
    @Transactional
    public void detectarAlertasIntegridadUbicacion() {
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        int horasDuplicado = Math.max(0, parametroInt(CLAVE_DUPLICADO_HORAS, DEFECTO_DUPLICADO_HORAS));
        LocalDateTime corte = ahora.minusHours(horasDuplicado);

        int creadas = 0;
        for (IntegridadUbicacionResponse item : ubicacionService.detectarInconsistencias()) {
            if (alertaRepository.existsByTipoAndReferenciaAndFechaCreacionAfter(
                    Alerta.TipoAlerta.INCONSISTENCIA_UBICACION, item.getLoteId(), corte)) {
                continue;
            }
            String clave = clave(Alerta.TipoAlerta.INCONSISTENCIA_UBICACION, item.getLoteId(), null);
            if (alertaRepository.existsByClaveActiva(clave)) {
                continue;
            }
            String titulo = "Inconsistencia de ubicación: " + item.getProductoNombre();
            String mensaje = "El lote " + item.getLoteNumero() + " del producto "
                    + item.getProductoNombre() + " tiene stock total " + item.getStockTotal()
                    + " pero la suma de sus ubicaciones es " + item.getSumaUbicaciones()
                    + " (diferencia " + item.getDiferencia() + ").";
            if (crear(Alerta.TipoAlerta.INCONSISTENCIA_UBICACION, Alerta.Severidad.ALTA,
                    titulo, mensaje, item.getLoteId(), null, clave, ahora)) {
                creadas++;
            }
        }
        if (creadas > 0) {
            log.info("Detección de integridad de ubicaciones: {} alerta(s) creada(s)", creadas);
        }
    }

    @Override
    @Transactional
    public void detectarAlertasTransferenciasPendientes() {
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        int horasLimite = Math.max(0, parametroInt(
                CLAVE_TRANSFERENCIA_HORAS, DEFECTO_TRANSFERENCIA_HORAS));
        LocalDateTime limite = ahora.minusHours(horasLimite);

        List<TransferenciaStock> pendientes = transferenciaStockRepository
                .findByEstadoOrderByFechaSolicitudAsc(TransferenciaStock.EstadoTransferencia.SOLICITADA);
        Set<Integer> vigentes = new HashSet<>();
        int creadas = 0;
        int actualizadas = 0;

        for (TransferenciaStock transferencia : pendientes) {
            vigentes.add(transferencia.getId());
            boolean superaPlazo = transferencia.getFechaSolicitud() != null
                    && transferencia.getFechaSolicitud().isBefore(limite);
            Alerta.Severidad severidad = superaPlazo
                    ? Alerta.Severidad.ALTA : Alerta.Severidad.MEDIA;
            String clave = clave(Alerta.TipoAlerta.TRANSFERENCIA_PENDIENTE,
                    transferencia.getId(), null);

            var activa = alertaRepository.findByClaveActiva(clave);
            if (activa.isPresent()) {
                Alerta alerta = activa.get();
                if (superaPlazo && alerta.getSeveridad() != Alerta.Severidad.ALTA) {
                    alerta.setSeveridad(Alerta.Severidad.ALTA);
                    alerta.setMensaje(truncar(mensajeTransferenciaPendiente(
                            transferencia, ahora, horasLimite), 500));
                    alertaRepository.save(alerta);
                    actualizadas++;
                }
                continue;
            }

            String titulo = "Transferencia pendiente: " + transferencia.getCodigo();
            String mensaje = mensajeTransferenciaPendiente(transferencia, ahora, horasLimite);
            if (crear(Alerta.TipoAlerta.TRANSFERENCIA_PENDIENTE, severidad, titulo, mensaje,
                    transferencia.getId(), null, clave, ahora)) {
                creadas++;
            }
        }

        int resueltas = 0;
        for (Alerta alerta : alertaRepository.findByTipoAndEstadoIn(
                Alerta.TipoAlerta.TRANSFERENCIA_PENDIENTE, ESTADOS_ACTIVOS)) {
            if (vigentes.contains(alerta.getReferencia())) {
                continue;
            }
            alerta.setEstado(Alerta.EstadoAlerta.resuelta);
            alerta.setFechaResolucion(ahora);
            alerta.setResueltoPor(RESUELTO_POR_SISTEMA);
            alerta.setClaveActiva(null);
            alertaRepository.save(alerta);
            resueltas++;
        }

        if (creadas > 0 || actualizadas > 0 || resueltas > 0) {
            log.info("Detección de transferencias pendientes (RF37): {} creada(s), "
                    + "{} actualizada(s), {} resuelta(s)", creadas, actualizadas, resueltas);
        }
    }

    private String mensajeTransferenciaPendiente(TransferenciaStock transferencia,
                                                 LocalDateTime ahora, int horasLimite) {
        long horas = transferencia.getFechaSolicitud() == null ? 0
                : Math.max(0, ChronoUnit.HOURS.between(transferencia.getFechaSolicitud(), ahora));
        return "La transferencia " + transferencia.getCodigo()
                + " del lote " + transferencia.getLote().getLote()
                + " (" + transferencia.getLote().getProducto().getNombre() + ")"
                + " de " + transferencia.getUbicacionOrigen().getCodigo()
                + " a " + transferencia.getUbicacionDestino().getCodigo()
                + " por " + transferencia.getCantidad() + " unidad(es) lleva " + horas
                + " hora(s) sin resolverse (límite configurado: " + horasLimite + " horas)."
                + " Motivo: " + transferencia.getMotivo();
    }

    // ============================================================
    // CONSULTA
    // ============================================================

    @Override
    @Transactional(readOnly = true)
    public AlertasPaginaResponse listar(String severidad, String estado, String tipo, String busqueda,
                                        int pagina, int tamano) {
        Alerta.Severidad severidadFiltro = parseSeveridad(severidad);
        Alerta.EstadoAlerta estadoFiltro = parseEstado(estado);
        Alerta.TipoAlerta tipoFiltro = parseTipo(tipo);
        validarTipoVisible(tipoFiltro);

        Specification<Alerta> filtro = especificacion(severidadFiltro, estadoFiltro, tipoFiltro, busqueda);
        int paginaSegura = Math.max(pagina, 0);
        int tamanoSeguro = tamano <= 0 ? 20 : Math.min(tamano, 100);

        Page<Alerta> resultado = alertaRepository.findAll(filtro,
                PageRequest.of(paginaSegura, tamanoSeguro,
                        Sort.by(Sort.Direction.DESC, "fechaCreacion")
                                .and(Sort.by(Sort.Direction.DESC, "id"))));

        return AlertasPaginaResponse.builder()
                .contenido(resultado.getContent().stream().map(this::toResponse).toList())
                .totalRegistros(resultado.getTotalElements())
                .pagina(resultado.getNumber())
                .tamano(resultado.getSize())
                .totalPaginas(resultado.getTotalPages())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AlertasResumenResponse resumen(int limite) {
        int limiteSeguro = limite <= 0 ? 5 : Math.min(limite, 20);
        Specification<Alerta> visibles = especificacion(null, null, null, null);
        Specification<Alerta> nuevas = visibles.and(
                (root, query, cb) -> cb.equal(root.get("estado"), Alerta.EstadoAlerta.nueva));

        Map<String, Long> porSeveridad = new LinkedHashMap<>();
        long total = 0;
        for (Alerta.Severidad severidad : Alerta.Severidad.values()) {
            long cantidad = alertaRepository.count(nuevas.and(
                    (root, query, cb) -> cb.equal(root.get("severidad"), severidad)));
            porSeveridad.put(severidad.name(), cantidad);
            total += cantidad;
        }

        Page<Alerta> ultimas = alertaRepository.findAll(visibles,
                PageRequest.of(0, limiteSeguro,
                        Sort.by(Sort.Direction.DESC, "fechaCreacion")
                                .and(Sort.by(Sort.Direction.DESC, "id"))));

        return AlertasResumenResponse.builder()
                .nuevaPorSeveridad(porSeveridad)
                .totalNuevas(total)
                .ultimas(ultimas.getContent().stream().map(this::toResponse).toList())
                .build();
    }

    // ============================================================
    // CAMBIOS DE ESTADO POR USUARIOS
    // ============================================================

    @Override
    @Transactional
    public void marcarLeida(Integer id) {
        Alerta alerta = obtenerVisible(id);
        if (alerta.getEstado() == Alerta.EstadoAlerta.resuelta) {
            throw new BusinessException("La alerta ya está resuelta y no puede volver a 'leida'.");
        }
        if (alerta.getEstado() == Alerta.EstadoAlerta.leida) {
            return;
        }
        String estadoAnterior = alerta.getEstado().name();
        alerta.setEstado(Alerta.EstadoAlerta.leida);
        alerta.setFechaLectura(LocalDateTime.now(ZONA));
        alertaRepository.save(alerta);
        auditar(AuditoriaEvento.Accion.ALERTA_LEIDA,
                "Alerta marcada como leída: " + alerta.getTitulo(),
                estadoAnterior, Alerta.EstadoAlerta.leida.name(), alerta.getId());
    }

    @Override
    @Transactional
    public void marcarLeidas(List<Integer> ids) {
        List<Alerta> alertas = cargarVisibles(ids);
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        List<Alerta> cambiadas = new ArrayList<>();
        for (Alerta alerta : alertas) {
            if (alerta.getEstado() == Alerta.EstadoAlerta.nueva) {
                alerta.setEstado(Alerta.EstadoAlerta.leida);
                alerta.setFechaLectura(ahora);
                cambiadas.add(alerta);
            }
        }
        if (cambiadas.isEmpty()) {
            return;
        }
        alertaRepository.saveAll(cambiadas);
        for (Alerta alerta : cambiadas) {
            auditar(AuditoriaEvento.Accion.ALERTA_LEIDA,
                    "Alerta marcada como leída: " + alerta.getTitulo(),
                    Alerta.EstadoAlerta.nueva.name(), Alerta.EstadoAlerta.leida.name(), alerta.getId());
        }
    }

    @Override
    @Transactional
    public void marcarTodasLeidas() {
        Specification<Alerta> filtro = especificacion(null, Alerta.EstadoAlerta.nueva, null, null);
        List<Alerta> alertas = alertaRepository.findAll(filtro);
        if (alertas.isEmpty()) {
            return;
        }
        LocalDateTime ahora = LocalDateTime.now(ZONA);
        for (Alerta alerta : alertas) {
            alerta.setEstado(Alerta.EstadoAlerta.leida);
            alerta.setFechaLectura(ahora);
        }
        alertaRepository.saveAll(alertas);
        for (Alerta alerta : alertas) {
            auditar(AuditoriaEvento.Accion.ALERTA_LEIDA,
                    "Alerta marcada como leída: " + alerta.getTitulo(),
                    Alerta.EstadoAlerta.nueva.name(), Alerta.EstadoAlerta.leida.name(), alerta.getId());
        }
    }

    @Override
    @Transactional
    public void resolver(Integer id) {
        validarAdmin();
        Alerta alerta = alertaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Alerta no encontrada con ID: " + id));
        resolverComoUsuario(alerta);
    }

    @Override
    @Transactional
    public void resolver(List<Integer> ids) {
        validarAdmin();
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("No se seleccionaron alertas.");
        }
        List<Integer> distintos = ids.stream().filter(Objects::nonNull).distinct().toList();
        List<Alerta> alertas = alertaRepository.findAllById(distintos);
        if (alertas.size() != distintos.size()) {
            throw new ResourceNotFoundException("Una o más alertas seleccionadas no existen.");
        }
        for (Alerta alerta : alertas) {
            resolverComoUsuario(alerta);
        }
    }

    // ============================================================
    // APOYO
    // ============================================================

    private void resolverComoUsuario(Alerta alerta) {
        if (alerta.getEstado() == Alerta.EstadoAlerta.resuelta) {
            return;
        }
        String estadoAnterior = alerta.getEstado().name();
        Usuario usuario = securityUtils.getUsuarioAutenticado();
        alerta.setEstado(Alerta.EstadoAlerta.resuelta);
        alerta.setFechaResolucion(LocalDateTime.now(ZONA));
        alerta.setResueltoPor(truncar(usuario.getUsuario(), 100));
        alerta.setClaveActiva(null);
        alertaRepository.save(alerta);
        auditar(AuditoriaEvento.Accion.ALERTA_RESUELTA,
                "Alerta resuelta: " + alerta.getTitulo(),
                estadoAnterior, Alerta.EstadoAlerta.resuelta.name(), alerta.getId());
    }

    private int resolverObsoletas(Collection<Alerta> activas, Set<Alerta.TipoAlerta> alcance,
                                  Set<String> vigentes, LocalDateTime ahora) {
        int resueltas = 0;
        for (Alerta alerta : activas) {
            if (alerta.getEstado() == Alerta.EstadoAlerta.resuelta || !alcance.contains(alerta.getTipo())) {
                continue;
            }
            String clave = alerta.getClaveActiva() != null ? alerta.getClaveActiva() : claveDe(alerta);
            if (vigentes.contains(clave)) {
                continue;
            }
            alerta.setEstado(Alerta.EstadoAlerta.resuelta);
            alerta.setFechaResolucion(ahora);
            alerta.setResueltoPor(RESUELTO_POR_SISTEMA);
            alerta.setClaveActiva(null);
            alertaRepository.save(alerta);
            resueltas++;
        }
        return resueltas;
    }

    private boolean escalarStock(Alerta alerta, Alerta.Severidad severidad, String nombre,
                                 int stock, int stockMinimo) {
        if (alerta.getSeveridad() != null
                && severidad.ordinal() <= alerta.getSeveridad().ordinal()) {
            return false;
        }
        String titulo = stock <= 0 ? "Producto sin stock: " + nombre : "Stock bajo: " + nombre;
        String mensaje = stock <= 0
                ? "El producto " + nombre + " no tiene stock disponible (mínimo " + stockMinimo + ")."
                : "El producto " + nombre + " tiene " + stock
                        + " unidades y el mínimo configurado es " + stockMinimo + ".";
        alerta.setSeveridad(severidad);
        alerta.setTitulo(truncar(titulo, 200));
        alerta.setMensaje(truncar(mensaje, 500));
        alertaRepository.save(alerta);
        return true;
    }

    private boolean crear(Alerta.TipoAlerta tipo, Alerta.Severidad severidad, String titulo,
                          String mensaje, Integer referencia, Integer umbral, String clave,
                          LocalDateTime ahora) {
        Alerta alerta = Alerta.builder()
                .tipo(tipo)
                .severidad(severidad)
                .estado(Alerta.EstadoAlerta.nueva)
                .titulo(truncar(titulo, 200))
                .mensaje(truncar(mensaje, 500))
                .referencia(referencia)
                .umbral(umbral)
                .claveActiva(clave)
                .fechaCreacion(ahora)
                .build();
        boolean creada = alertaRegistroHelper.crear(alerta);
        if (creada) {
            log.debug("Alerta creada [{}] con clave {}", tipo, clave);
        }
        return creada;
    }

    private Map<String, Alerta> indexarActivas(List<Alerta> relevantes) {
        Map<String, Alerta> activas = new HashMap<>();
        for (Alerta alerta : relevantes) {
            if (alerta.getEstado() != Alerta.EstadoAlerta.resuelta) {
                activas.putIfAbsent(claveDe(alerta), alerta);
            }
        }
        return activas;
    }

    private Set<String> clavesRecientes(List<Alerta> relevantes, LocalDateTime corte) {
        Set<String> claves = new HashSet<>();
        for (Alerta alerta : relevantes) {
            if (!alerta.getFechaCreacion().isBefore(corte)) {
                claves.add(claveDe(alerta));
            }
        }
        return claves;
    }

    private String claveDe(Alerta alerta) {
        return clave(alerta.getTipo(), alerta.getReferencia(), alerta.getUmbral());
    }

    private String clave(Alerta.TipoAlerta tipo, Integer referencia, Integer umbral) {
        return tipo.name() + "|" + (referencia == null ? "-" : referencia)
                + "|" + (umbral == null ? "-" : umbral);
    }

    private Specification<Alerta> especificacion(Alerta.Severidad severidad,
                                                 Alerta.EstadoAlerta estado,
                                                 Alerta.TipoAlerta tipo,
                                                 String busqueda) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!esAdmin()) {
                predicates.add(cb.not(root.get("tipo").in(TIPOS_SOLO_ADMIN)));
            }
            if (severidad != null) {
                predicates.add(cb.equal(root.get("severidad"), severidad));
            }
            if (estado != null) {
                predicates.add(cb.equal(root.get("estado"), estado));
            }
            if (tipo != null) {
                predicates.add(cb.equal(root.get("tipo"), tipo));
            }
            if (busqueda != null && !busqueda.isBlank()) {
                String patron = "%" + busqueda.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("titulo")), patron),
                        cb.like(cb.lower(root.get("mensaje")), patron)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Alerta obtenerVisible(Integer id) {
        Alerta alerta = alertaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Alerta no encontrada con ID: " + id));
        validarVisible(alerta);
        return alerta;
    }

    private List<Alerta> cargarVisibles(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("No se seleccionaron alertas.");
        }
        List<Integer> distintos = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distintos.isEmpty()) {
            throw new BusinessException("No se seleccionaron alertas.");
        }
        List<Alerta> alertas = alertaRepository.findAllById(distintos);
        if (alertas.size() != distintos.size()) {
            throw new ResourceNotFoundException("Una o más alertas seleccionadas no existen.");
        }
        alertas.forEach(this::validarVisible);
        return alertas;
    }

    private void validarVisible(Alerta alerta) {
        if (!esAdmin() && TIPOS_SOLO_ADMIN.contains(alerta.getTipo())) {
            throw new PermisoDenegadoException("No tienes permisos para acceder a esta alerta.");
        }
    }

    private void validarTipoVisible(Alerta.TipoAlerta tipo) {
        if (tipo != null && !esAdmin() && TIPOS_SOLO_ADMIN.contains(tipo)) {
            throw new PermisoDenegadoException("No tienes permisos para consultar este tipo de alerta.");
        }
    }

    private void validarAdmin() {
        if (!esAdmin()) {
            throw new PermisoDenegadoException("Solo un administrador puede resolver alertas.");
        }
    }

    private boolean esAdmin() {
        return securityUtils.hasRole("admin");
    }

    private void auditar(AuditoriaEvento.Accion accion, String descripcion,
                         String valorAnterior, String valorNuevo, Integer alertaId) {
        auditoriaRegistroService.registrar(accion, MODULO, descripcion,
                valorAnterior, valorNuevo, String.valueOf(alertaId));
    }

    private AlertaResponse toResponse(Alerta alerta) {
        return AlertaResponse.builder()
                .id(alerta.getId())
                .tipo(alerta.getTipo())
                .severidad(alerta.getSeveridad())
                .estado(alerta.getEstado())
                .titulo(alerta.getTitulo())
                .mensaje(alerta.getMensaje())
                .referencia(alerta.getReferencia())
                .umbral(alerta.getUmbral())
                .fechaCreacion(alerta.getFechaCreacion())
                .fechaLectura(alerta.getFechaLectura())
                .fechaResolucion(alerta.getFechaResolucion())
                .resueltoPor(alerta.getResueltoPor())
                .build();
    }

    private Alerta.Severidad parseSeveridad(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return Alerta.Severidad.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Severidad no válida: " + valor);
        }
    }

    private Alerta.EstadoAlerta parseEstado(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return Alerta.EstadoAlerta.valueOf(valor.trim().toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Estado de alerta no válido: " + valor);
        }
    }

    private Alerta.TipoAlerta parseTipo(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return Alerta.TipoAlerta.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Tipo de alerta no válido: " + valor);
        }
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
