package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.AnularTransferenciaRequest;
import com.example.proyecto.app.dto.request.TransferenciaStockRequest;
import com.example.proyecto.app.dto.response.TransferenciaPendientesContadorResponse;
import com.example.proyecto.app.dto.response.TransferenciaStockPaginaResponse;
import com.example.proyecto.app.dto.response.TransferenciaStockResponse;
import com.example.proyecto.app.dto.response.TransferenciaUbicacionStockResponse;
import com.example.proyecto.app.entity.Alerta;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Lote;
import com.example.proyecto.app.entity.TransferenciaStock;
import com.example.proyecto.app.entity.Ubicacion;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.MovimientoInvalidoException;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.PermisoDenegadoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.exception.StockInsuficienteException;
import com.example.proyecto.app.repository.AlertaRepository;
import com.example.proyecto.app.repository.LoteRepository;
import com.example.proyecto.app.repository.LoteUbicacionRepository;
import com.example.proyecto.app.repository.TransferenciaStockRepository;
import com.example.proyecto.app.repository.UbicacionRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.LoteStockService;
import com.example.proyecto.app.service.TransferenciaStockService;
import com.example.proyecto.app.util.SecurityUtils;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransferenciaStockServiceImpl implements TransferenciaStockService {

    private static final ZoneId ZONA = ZoneId.of("America/Lima");
    private static final String MODULO = "TRANSFERENCIAS_STOCK";
    private static final String TIPO_ALERTA_PENDIENTE = "TRANSFERENCIA_PENDIENTE";

    private final TransferenciaStockRepository transferenciaRepository;
    private final LoteRepository loteRepository;
    private final UbicacionRepository ubicacionRepository;
    private final LoteUbicacionRepository loteUbicacionRepository;
    private final AlertaRepository alertaRepository;
    private final LoteStockService loteStockService;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final SecurityUtils securityUtils;

    // ============================================================
    // SOLICITUD
    // ============================================================

    @Override
    @Transactional
    public TransferenciaStockResponse solicitar(TransferenciaStockRequest request) {
        Usuario usuario = usuarioAutenticado();
        validarPermisoSolicitar();
        TransferenciaStock transferencia = crearSolicitudInterna(request, usuario);
        return toResponse(transferencia);
    }

    @Override
    @Transactional
    public TransferenciaStockResponse crearYCompletar(TransferenciaStockRequest request) {
        Usuario usuario = usuarioAutenticado();
        validarAdmin();
        TransferenciaStock transferencia = crearSolicitudInterna(request, usuario);
        return completarInterna(transferencia, usuario);
    }

    // ============================================================
    // COMPLETAR / ANULAR
    // ============================================================

    @Override
    @Transactional
    public TransferenciaStockResponse completar(Integer id) {
        Usuario usuario = usuarioAutenticado();
        validarAdmin();
        TransferenciaStock transferencia = obtenerParaActualizar(id);
        return completarInterna(transferencia, usuario);
    }

    @Override
    @Transactional
    public TransferenciaStockResponse anular(Integer id, AnularTransferenciaRequest request) {
        if (request == null || request.getMotivoAnulacion() == null
                || request.getMotivoAnulacion().isBlank()) {
            throw new ParametroInvalidoException("El motivo de anulación es obligatorio.");
        }
        Usuario usuario = usuarioAutenticado();
        TransferenciaStock transferencia = obtenerParaActualizar(id);
        validarPermisoAnular(transferencia, usuario);

        Lote lote = bloquearLote(transferencia.getLote().getId());
        if (transferencia.getEstado() != TransferenciaStock.EstadoTransferencia.SOLICITADA) {
            throw new MovimientoInvalidoException(
                    "La transferencia " + transferencia.getCodigo() + " ya está "
                    + transferencia.getEstado() + " y no puede anularse.");
        }

        String estadoAnterior = transferencia.getEstado().name();
        transferencia.setEstado(TransferenciaStock.EstadoTransferencia.ANULADA);
        transferencia.setMotivoAnulacion(request.getMotivoAnulacion().trim());
        transferencia.setUsuarioResuelve(usuario);
        transferencia.setFechaResolucion(LocalDateTime.now(ZONA));
        guardarConControlOptimista(transferencia, "anularse");

        resolverAlertaPendiente(transferencia, usuario);
        auditar(AuditoriaEvento.Accion.TRANSFERENCIA_ANULADA,
                descripcion(transferencia, lote) + ". Motivo de anulación: "
                        + transferencia.getMotivoAnulacion(),
                estadoAnterior, transferencia.getEstado().name(), transferencia.getCodigo());
        return toResponse(transferencia);
    }

    // ============================================================
    // CONSULTAS
    // ============================================================

    @Override
    @Transactional(readOnly = true)
    public TransferenciaStockPaginaResponse listar(String estado, Integer loteId, Integer ubicacionId,
                                                   Integer usuarioSolicitaId, LocalDateTime desde,
                                                   LocalDateTime hasta, int pagina, int tamano) {
        Usuario usuario = usuarioAutenticado();
        boolean admin = esAdmin();
        TransferenciaStock.EstadoTransferencia estadoFiltro = parseEstado(estado);

        Specification<TransferenciaStock> filtro = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (admin) {
                if (usuarioSolicitaId != null) {
                    predicates.add(cb.equal(root.get("usuarioSolicita").get("id"), usuarioSolicitaId));
                }
            } else {
                predicates.add(cb.equal(root.get("usuarioSolicita").get("id"), usuario.getId()));
            }
            if (estadoFiltro != null) {
                predicates.add(cb.equal(root.get("estado"), estadoFiltro));
            }
            if (loteId != null) {
                predicates.add(cb.equal(root.get("lote").get("id"), loteId));
            }
            if (ubicacionId != null) {
                predicates.add(cb.or(
                        cb.equal(root.get("ubicacionOrigen").get("id"), ubicacionId),
                        cb.equal(root.get("ubicacionDestino").get("id"), ubicacionId)));
            }
            if (desde != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("fechaSolicitud"), desde));
            }
            if (hasta != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("fechaSolicitud"), hasta));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        int paginaSegura = Math.max(pagina, 0);
        int tamanoSeguro = tamano <= 0 ? 20 : Math.min(tamano, 100);
        Page<TransferenciaStock> resultado = transferenciaRepository.findAll(filtro,
                PageRequest.of(paginaSegura, tamanoSeguro,
                        Sort.by(Sort.Direction.DESC, "fechaSolicitud")
                                .and(Sort.by(Sort.Direction.DESC, "id"))));

        return TransferenciaStockPaginaResponse.builder()
                .contenido(resultado.getContent().stream().map(this::toResponse).toList())
                .totalRegistros(resultado.getTotalElements())
                .pagina(resultado.getNumber())
                .tamano(resultado.getSize())
                .totalPaginas(resultado.getTotalPages())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TransferenciaStockResponse obtener(Integer id) {
        Usuario usuario = usuarioAutenticado();
        TransferenciaStock transferencia = obtenerEntidad(id);
        if (!esAdmin() && !esPropia(transferencia, usuario)) {
            throw new PermisoDenegadoException(
                    "Solo puedes ver tus propias solicitudes de transferencia.");
        }
        return toResponse(transferencia);
    }

    @Override
    @Transactional(readOnly = true)
    public TransferenciaPendientesContadorResponse contarPendientes() {
        validarAdmin();
        long pendientes = transferenciaRepository.countByEstado(
                TransferenciaStock.EstadoTransferencia.SOLICITADA);
        return TransferenciaPendientesContadorResponse.builder()
                .pendientes(pendientes)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransferenciaUbicacionStockResponse> ubicacionesDeLote(Integer loteId) {
        usuarioAutenticado();
        loteRepository.findById(loteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lote no encontrado con ID: " + loteId));

        Map<Integer, Integer> stockPorUbicacion = new HashMap<>();
        loteUbicacionRepository.findByLoteId(loteId).forEach(saldo -> {
            int cantidad = saldo.getCantidad() == null ? 0 : saldo.getCantidad();
            stockPorUbicacion.merge(saldo.getUbicacion().getId(), cantidad, Integer::sum);
        });

        List<TransferenciaUbicacionStockResponse> respuesta = new ArrayList<>();
        for (Ubicacion ubicacion : ubicacionRepository.findByActivaTrueOrderByCodigoAsc()) {
            respuesta.add(TransferenciaUbicacionStockResponse.builder()
                    .loteId(loteId)
                    .ubicacionId(ubicacion.getId())
                    .ubicacionCodigo(ubicacion.getCodigo())
                    .ubicacionNombre(ubicacion.getNombre())
                    .ubicacionTipo(ubicacion.getTipo())
                    .activa(ubicacion.getActiva())
                    .stockDisponible(stockPorUbicacion.getOrDefault(ubicacion.getId(), 0))
                    .build());
        }
        return respuesta;
    }

    // ============================================================
    // FLUJO INTERNO
    // ============================================================

    private TransferenciaStock crearSolicitudInterna(TransferenciaStockRequest request, Usuario usuario) {
        if (request.getMotivo() == null || request.getMotivo().isBlank()) {
            throw new ParametroInvalidoException("El motivo de la solicitud es obligatorio.");
        }
        if (request.getCantidad() == null || request.getCantidad() <= 0) {
            throw new ParametroInvalidoException("La cantidad debe ser mayor a cero.");
        }

        Lote lote = bloquearLote(request.getLoteId());
        Ubicacion origen = obtenerActiva(request.getUbicacionOrigenId());
        Ubicacion destino = obtenerActiva(request.getUbicacionDestinoId());
        validarTransferencia(lote, origen, destino, request.getCantidad());

        TransferenciaStock transferencia = TransferenciaStock.builder()
                .lote(lote)
                .ubicacionOrigen(origen)
                .ubicacionDestino(destino)
                .cantidad(request.getCantidad())
                .estado(TransferenciaStock.EstadoTransferencia.SOLICITADA)
                .motivo(request.getMotivo().trim())
                .usuarioSolicita(usuario)
                .fechaSolicitud(LocalDateTime.now(ZONA))
                .build();
        transferencia = transferenciaRepository.saveAndFlush(transferencia);
        transferencia.setCodigo(String.format("TRF-%06d", transferencia.getId()));
        transferenciaRepository.save(transferencia);

        auditar(AuditoriaEvento.Accion.TRANSFERENCIA_SOLICITADA,
                descripcion(transferencia, lote),
                null, TransferenciaStock.EstadoTransferencia.SOLICITADA.name(),
                transferencia.getCodigo());
        return transferencia;
    }

    private TransferenciaStockResponse completarInterna(TransferenciaStock transferencia, Usuario usuario) {
        Lote lote = bloquearLote(transferencia.getLote().getId());
        if (transferencia.getEstado() != TransferenciaStock.EstadoTransferencia.SOLICITADA) {
            throw new MovimientoInvalidoException(
                    "La transferencia " + transferencia.getCodigo() + " ya está "
                    + transferencia.getEstado() + " y no puede completarse.");
        }

        Ubicacion origen = obtenerActiva(transferencia.getUbicacionOrigen().getId());
        Ubicacion destino = obtenerActiva(transferencia.getUbicacionDestino().getId());
        validarTransferencia(lote, origen, destino, transferencia.getCantidad());

        String estadoAnterior = transferencia.getEstado().name();
        loteStockService.trasladar(lote.getId(), origen.getId(), destino.getId(),
                transferencia.getCantidad(), transferencia.getMotivo(), transferencia.getId());

        transferencia.setEstado(TransferenciaStock.EstadoTransferencia.COMPLETADA);
        transferencia.setUsuarioResuelve(usuario);
        transferencia.setFechaResolucion(LocalDateTime.now(ZONA));
        guardarConControlOptimista(transferencia, "completarse");

        resolverAlertaPendiente(transferencia, usuario);
        auditar(AuditoriaEvento.Accion.TRANSFERENCIA_COMPLETADA,
                descripcion(transferencia, lote),
                estadoAnterior, transferencia.getEstado().name(), transferencia.getCodigo());
        return toResponse(transferencia);
    }

    private void validarTransferencia(Lote lote, Ubicacion origen, Ubicacion destino, Integer cantidad) {
        if (cantidad == null || cantidad <= 0) {
            throw new ParametroInvalidoException("La cantidad debe ser mayor a cero.");
        }
        if (origen.getId().equals(destino.getId())) {
            throw new ParametroInvalidoException(
                    "La ubicación de origen y destino no pueden ser la misma.");
        }
        validarCadenaFrio(lote.getProducto(), destino);

        int stockTotal = lote.getCantidad() == null ? 0 : lote.getCantidad();
        if (cantidad > stockTotal) {
            throw new StockInsuficienteException(
                    "La cantidad solicitada (" + cantidad + ") supera el stock total del lote "
                    + lote.getLote() + " (" + stockTotal + ").");
        }

        Integer disponibleEnOrigen = loteUbicacionRepository
                .findByLoteIdAndUbicacionId(lote.getId(), origen.getId())
                .map(saldo -> saldo.getCantidad() == null ? 0 : saldo.getCantidad())
                .orElse(null);
        if (disponibleEnOrigen == null || disponibleEnOrigen <= 0) {
            throw new StockInsuficienteException(
                    "El lote " + lote.getLote() + " no tiene stock en la ubicación de origen.");
        }
        if (cantidad > disponibleEnOrigen) {
            throw new StockInsuficienteException(
                    "Stock insuficiente en " + origen.getCodigo() + ": disponible "
                    + disponibleEnOrigen + ", solicitado " + cantidad + ".");
        }
    }

    private void validarCadenaFrio(com.example.proyecto.app.entity.Producto producto, Ubicacion destino) {
        if (producto != null && Boolean.TRUE.equals(producto.getRequiereCadenaFrio())
                && destino.getTipo() != Ubicacion.TipoUbicacion.REFRIGERADO) {
            throw new ParametroInvalidoException(
                    "El producto '" + producto.getNombre() + "' requiere cadena de frío: "
                    + "solo puede almacenarse en ubicaciones de tipo REFRIGERADO.");
        }
    }

    private void guardarConControlOptimista(TransferenciaStock transferencia, String accion) {
        try {
            transferenciaRepository.saveAndFlush(transferencia);
        } catch (ObjectOptimisticLockingFailureException | OptimisticLockException e) {
            log.warn("Conflicto de concurrencia al {} la transferencia {}: {}",
                    accion, transferencia.getCodigo(), e.getMessage(), e);
            throw new BusinessException(
                    "La transferencia fue modificada por otro usuario. "
                    + "Vuelve a consultarla e inténtalo de nuevo.", e);
        }
    }

    private void resolverAlertaPendiente(TransferenciaStock transferencia, Usuario usuario) {
        String clave = claveAlertaPendiente(transferencia.getId());
        alertaRepository.findByClaveActiva(clave).ifPresent(alerta -> {
            alerta.setEstado(Alerta.EstadoAlerta.resuelta);
            alerta.setFechaResolucion(LocalDateTime.now(ZONA));
            alerta.setResueltoPor(truncar(usuario.getUsuario(), 100));
            alerta.setClaveActiva(null);
            alertaRepository.save(alerta);
        });
    }

    // ============================================================
    // APOYO
    // ============================================================

    private TransferenciaStock obtenerEntidad(Integer id) {
        return transferenciaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Transferencia no encontrada con ID: " + id));
    }

    private TransferenciaStock obtenerParaActualizar(Integer id) {
        return transferenciaRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Transferencia no encontrada con ID: " + id));
    }

    private Lote bloquearLote(Integer loteId) {
        return loteRepository.findByIdForUpdate(loteId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Lote no encontrado con ID: " + loteId));
    }

    private Ubicacion obtenerActiva(Integer ubicacionId) {
        Ubicacion ubicacion = ubicacionRepository.findById(ubicacionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Ubicación no encontrada con ID: " + ubicacionId));
        if (!Boolean.TRUE.equals(ubicacion.getActiva())) {
            throw new ParametroInvalidoException(
                    "La ubicación '" + ubicacion.getCodigo() + "' está inactiva.");
        }
        return ubicacion;
    }

    private Usuario usuarioAutenticado() {
        return securityUtils.getUsuarioAutenticado();
    }

    private boolean esAdmin() {
        return securityUtils.hasRole("admin");
    }

    private boolean esVendedor() {
        return securityUtils.hasRole("vendedor");
    }

    private void validarAdmin() {
        if (!esAdmin()) {
            throw new PermisoDenegadoException("Solo un administrador puede realizar esta acción.");
        }
    }

    private void validarPermisoSolicitar() {
        if (!esAdmin() && !esVendedor()) {
            throw new PermisoDenegadoException(
                    "No tienes permisos para solicitar transferencias de stock.");
        }
    }

    private void validarPermisoAnular(TransferenciaStock transferencia, Usuario usuario) {
        if (!esAdmin() && !esPropia(transferencia, usuario)) {
            throw new PermisoDenegadoException(
                    "Solo puedes anular tus propias solicitudes de transferencia.");
        }
    }

    private boolean esPropia(TransferenciaStock transferencia, Usuario usuario) {
        return transferencia.getUsuarioSolicita() != null
                && transferencia.getUsuarioSolicita().getId() != null
                && transferencia.getUsuarioSolicita().getId().equals(usuario.getId());
    }

    private TransferenciaStock.EstadoTransferencia parseEstado(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return TransferenciaStock.EstadoTransferencia.valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Estado de transferencia no válido: " + valor);
        }
    }

    private String claveAlertaPendiente(Integer transferenciaId) {
        return TIPO_ALERTA_PENDIENTE + "|" + transferenciaId + "|-";
    }

    private String advertenciaSiVencido(Lote lote) {
        boolean vencido = lote != null && (lote.getEstado() == Lote.EstadoLote.vencido
                || (lote.getFechaVencimiento() != null
                        && lote.getFechaVencimiento().isBefore(LocalDate.now(ZONA))));
        if (!vencido) {
            return null;
        }
        return "Atención: el lote " + lote.getLote() + " está vencido (vence el "
                + lote.getFechaVencimiento() + "). La transferencia no fue bloqueada por este motivo.";
    }

    private String descripcion(TransferenciaStock transferencia, Lote lote) {
        return "Transferencia " + transferencia.getCodigo()
                + " del lote " + lote.getLote()
                + " (" + lote.getProducto().getNombre() + ")"
                + " de " + transferencia.getUbicacionOrigen().getCodigo()
                + " a " + transferencia.getUbicacionDestino().getCodigo()
                + " por " + transferencia.getCantidad() + " unidad(es)."
                + " Motivo: " + transferencia.getMotivo();
    }

    private void auditar(AuditoriaEvento.Accion accion, String descripcion,
                         String anterior, String nuevo, String referencia) {
        auditoriaRegistroService.registrar(accion, MODULO, descripcion,
                anterior, nuevo, referencia);
    }

    private String truncar(String valor, int maximo) {
        if (valor == null) {
            return null;
        }
        return valor.length() > maximo ? valor.substring(0, maximo) : valor;
    }

    private TransferenciaStockResponse toResponse(TransferenciaStock t) {
        Lote lote = t.getLote();
        return TransferenciaStockResponse.builder()
                .id(t.getId())
                .codigo(t.getCodigo())
                .loteId(lote == null ? null : lote.getId())
                .loteNumero(lote == null ? null : lote.getLote())
                .productoNombre(lote == null || lote.getProducto() == null
                        ? null : lote.getProducto().getNombre())
                .ubicacionOrigenId(t.getUbicacionOrigen() == null ? null : t.getUbicacionOrigen().getId())
                .ubicacionOrigenCodigo(t.getUbicacionOrigen() == null ? null : t.getUbicacionOrigen().getCodigo())
                .ubicacionOrigenNombre(t.getUbicacionOrigen() == null ? null : t.getUbicacionOrigen().getNombre())
                .ubicacionDestinoId(t.getUbicacionDestino() == null ? null : t.getUbicacionDestino().getId())
                .ubicacionDestinoCodigo(t.getUbicacionDestino() == null ? null : t.getUbicacionDestino().getCodigo())
                .ubicacionDestinoNombre(t.getUbicacionDestino() == null ? null : t.getUbicacionDestino().getNombre())
                .cantidad(t.getCantidad())
                .estado(t.getEstado())
                .motivo(t.getMotivo())
                .motivoAnulacion(t.getMotivoAnulacion())
                .usuarioSolicitaId(t.getUsuarioSolicita() == null ? null : t.getUsuarioSolicita().getId())
                .usuarioSolicitaNombre(t.getUsuarioSolicita() == null ? null : t.getUsuarioSolicita().getUsuario())
                .fechaSolicitud(t.getFechaSolicitud())
                .usuarioResuelveId(t.getUsuarioResuelve() == null ? null : t.getUsuarioResuelve().getId())
                .usuarioResuelveNombre(t.getUsuarioResuelve() == null ? null : t.getUsuarioResuelve().getUsuario())
                .fechaResolucion(t.getFechaResolucion())
                .version(t.getVersion())
                .advertencia(advertenciaSiVencido(lote))
                .build();
    }
}
