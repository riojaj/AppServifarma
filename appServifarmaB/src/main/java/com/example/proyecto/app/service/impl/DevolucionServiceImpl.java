package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.DevolucionItemRequest;
import com.example.proyecto.app.dto.request.DevolucionRequest;
import com.example.proyecto.app.dto.response.DevolucionDetalleResponse;
import com.example.proyecto.app.dto.response.DevolucionPagoResponse;
import com.example.proyecto.app.dto.response.DevolucionPaginaResponse;
import com.example.proyecto.app.dto.response.DevolucionResponse;
import com.example.proyecto.app.dto.response.NotaCreditoDevolucionResponse;
import com.example.proyecto.app.dto.response.VentaDevolucionDisponibleResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Caja;
import com.example.proyecto.app.entity.DetalleDevolucion;
import com.example.proyecto.app.entity.DetalleVenta;
import com.example.proyecto.app.entity.DetalleVentaUbicacion;
import com.example.proyecto.app.entity.Devolucion;
import com.example.proyecto.app.entity.DevolucionPago;
import com.example.proyecto.app.entity.MovimientoCaja;
import com.example.proyecto.app.entity.MovimientoStock;
import com.example.proyecto.app.entity.NotaCredito;
import com.example.proyecto.app.entity.Ubicacion;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.entity.VentaPago;
import com.example.proyecto.app.exception.CajaCerradaException;
import com.example.proyecto.app.exception.DuplicadoException;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.PermisoDenegadoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.exception.VentaAnuladaException;
import com.example.proyecto.app.repository.CajaRepository;
import com.example.proyecto.app.repository.DetalleDevolucionRepository;
import com.example.proyecto.app.repository.DetalleVentaRepository;
import com.example.proyecto.app.repository.DetalleVentaUbicacionRepository;
import com.example.proyecto.app.repository.DevolucionPagoRepository;
import com.example.proyecto.app.repository.DevolucionRepository;
import com.example.proyecto.app.repository.LoteRepository;
import com.example.proyecto.app.repository.MovimientoCajaRepository;
import com.example.proyecto.app.repository.MovimientoStockRepository;
import com.example.proyecto.app.repository.NotaCreditoRepository;
import com.example.proyecto.app.repository.UsuarioRepository;
import com.example.proyecto.app.repository.VentaPagoRepository;
import com.example.proyecto.app.repository.VentaRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ComprobanteEmisionService;
import com.example.proyecto.app.service.DevolucionService;
import com.example.proyecto.app.service.LoteStockService;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.util.SecurityUtils;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DevolucionServiceImpl implements DevolucionService {

    private static final Logger log = LoggerFactory.getLogger(DevolucionServiceImpl.class);

    private static final String CLAVE_DIAS_LIMITE = "dias_limite_devolucion";
    private static final int DIAS_LIMITE_DEFECTO = 7;
    private static final int TAMANO_DEFECTO = 20;
    private static final int TAMANO_MAXIMO = 100;
    private static final String ESTADO_NOTA_CREDITO = "PENDIENTE_EMISION_ELECTRONICA";

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final LoteRepository loteRepository;
    private final VentaPagoRepository ventaPagoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CajaRepository cajaRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final DevolucionRepository devolucionRepository;
    private final DetalleDevolucionRepository detalleDevolucionRepository;
    private final DevolucionPagoRepository devolucionPagoRepository;
    private final NotaCreditoRepository notaCreditoRepository;
    private final ComprobanteEmisionService comprobanteEmisionService;
    private final MovimientoCajaRepository movimientoCajaRepository;
    private final ParametroSistemaService parametroSistemaService;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final SecurityUtils securityUtils;
    private final PasswordEncoder passwordEncoder;
    private final LoteStockService loteStockService;
    private final DetalleVentaUbicacionRepository detalleVentaUbicacionRepository;

    // ==============================
    // CONSULTA DE VENTA PARA DEVOLUCIÓN
    // ==============================

    @Override
    public VentaDevolucionDisponibleResponse consultarVentaParaDevolucion(Integer ventaId) {
        Venta venta = ventaRepository.findByIdWithDetalles(ventaId)
                .orElseThrow(() -> new ResourceNotFoundException("Venta con ID " + ventaId + " no encontrada."));

        int diasLimite = obtenerDiasLimite();
        long diasTranscurridos = diasTranscurridos(venta);
        long diasRestantes = Math.max(0, diasLimite - diasTranscurridos);
        BigDecimal montoDevuelto = devolucionRepository.sumMontoByVentaId(ventaId, Devolucion.Estado.aprobada);
        LocalDate hoy = LocalDate.now();

        List<VentaDevolucionDisponibleResponse.Item> items = new ArrayList<>();
        if (venta.getDetalles() != null) {
            for (DetalleVenta detalle : venta.getDetalles()) {
                int devuelta = detalle.getCantidadDevuelta() == null ? 0 : detalle.getCantidadDevuelta();
                int devolvible = Math.max(0, detalle.getCantidad() - devuelta);
                BigDecimal precio = detalle.getPrecioUnitarioVenta() == null
                        ? BigDecimal.ZERO : detalle.getPrecioUnitarioVenta();
                boolean vencido = detalle.getLote().getFechaVencimiento().isBefore(hoy);
                items.add(VentaDevolucionDisponibleResponse.Item.builder()
                        .detalleVentaId(detalle.getId())
                        .productoId(detalle.getLote().getProducto().getId())
                        .productoNombre(detalle.getLote().getProducto().getNombre())
                        .loteId(detalle.getLote().getId())
                        .lote(detalle.getLote().getLote())
                        .fechaVencimiento(detalle.getLote().getFechaVencimiento())
                        .loteVencido(vencido)
                        .cantidadVendida(detalle.getCantidad())
                        .cantidadDevuelta(devuelta)
                        .cantidadDevolvible(devolvible)
                        .precioUnitarioVenta(precio.setScale(2, RoundingMode.HALF_UP))
                        .montoDevolvible(precio.multiply(BigDecimal.valueOf(devolvible))
                                .setScale(2, RoundingMode.HALF_UP))
                        .build());
            }
        }

        return VentaDevolucionDisponibleResponse.builder()
                .ventaId(venta.getId())
                .fechaVenta(venta.getFecha())
                .totalVenta(venta.getTotal())
                .estadoVenta(venta.getEstado() != null ? venta.getEstado().name().toUpperCase() : null)
                .anulada(venta.getEstado() == Venta.EstadoVenta.anulada)
                .diasLimite(diasLimite)
                .diasRestantes(diasRestantes)
                .montoDevuelto(montoDevuelto)
                .items(items)
                .build();
    }

    // ==============================
    // REGISTRO DE DEVOLUCIÓN / ANULACIÓN
    // ==============================

    @Override
    @Transactional
    public DevolucionResponse registrarDevolucion(DevolucionRequest request) {
        validarRequest(request);

        Venta venta = ventaRepository.findByIdForUpdate(request.getVentaId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Venta con ID " + request.getVentaId() + " no encontrada."));

        if (venta.getEstado() == Venta.EstadoVenta.anulada) {
            throw new VentaAnuladaException("La venta ya se encuentra anulada y no admite más devoluciones.");
        }

        Usuario solicitante = securityUtils.getUsuarioAutenticado();
        Usuario autorizador = autorizar(solicitante, request);

        int diasLimite = obtenerDiasLimite();
        long diasTranscurridos = diasTranscurridos(venta);
        if (diasTranscurridos > diasLimite) {
            throw new ParametroInvalidoException(
                    "La venta superó el plazo máximo de " + diasLimite + " días para devoluciones.");
        }

        Map<Integer, DetalleVenta> detallesVenta = new HashMap<>();
        if (venta.getDetalles() != null) {
            for (DetalleVenta detalle : venta.getDetalles()) {
                detallesVenta.put(detalle.getId(), detalle);
            }
        }
        if (detallesVenta.isEmpty()) {
            throw new ParametroInvalidoException("La venta no tiene detalles para devolver.");
        }

        Map<Integer, Integer> solicitado = new LinkedHashMap<>();
        Map<Integer, DetalleDevolucion.EstadoProducto> estados = new HashMap<>();
        for (DevolucionItemRequest item : request.getItems()) {
            if (solicitado.containsKey(item.getDetalleVentaId())) {
                throw new DuplicadoException(
                        "El detalle de venta " + item.getDetalleVentaId()
                                + " está repetido en la devolución.");
            }
            DetalleVenta detalle = detallesVenta.get(item.getDetalleVentaId());
            if (detalle == null) {
                throw new ParametroInvalidoException(
                        "El detalle de venta " + item.getDetalleVentaId()
                                + " no pertenece a la venta " + venta.getId() + ".");
            }
            if (item.getCantidad() == null || item.getCantidad() <= 0) {
                throw new ParametroInvalidoException("La cantidad a devolver debe ser mayor a cero.");
            }
            int yaDevuelta = valorSeguro(detalleDevolucionRepository
                    .sumCantidadByDetalleVentaId(detalle.getId()));
            int disponible = detalle.getCantidad() - yaDevuelta;
            if (item.getCantidad() > disponible) {
                throw new ParametroInvalidoException(
                        "La cantidad a devolver del producto " + detalle.getLote().getProducto().getNombre()
                                + " supera lo disponible (" + disponible + ").");
            }
            DetalleDevolucion.EstadoProducto estado = normalizarEstado(item.getEstadoProducto());
            if (detalle.getLote().getFechaVencimiento().isBefore(LocalDate.now())) {
                estado = DetalleDevolucion.EstadoProducto.vencido;
            }
            solicitado.put(detalle.getId(), item.getCantidad());
            estados.put(detalle.getId(), estado);
        }

        // Determinar si al final de esta operación toda la venta queda devuelta.
        boolean total = true;
        for (DetalleVenta detalle : detallesVenta.values()) {
            int yaDevuelta = valorSeguro(detalleDevolucionRepository
                    .sumCantidadByDetalleVentaId(detalle.getId()));
            int acumulada = yaDevuelta + solicitado.getOrDefault(detalle.getId(), 0);
            if (acumulada < detalle.getCantidad()) {
                total = false;
                break;
            }
        }

        BigDecimal montoTotal = calcularMonto(venta, solicitado);

        Devolucion devolucion = Devolucion.builder()
                .venta(venta)
                .fecha(LocalDateTime.now())
                .tipo(total ? Devolucion.Tipo.anulacion : Devolucion.Tipo.devolucion)
                .motivo(request.getMotivo().trim())
                .montoDevuelto(montoTotal)
                .usuarioSolicitante(solicitante)
                .usuarioAutorizador(autorizador)
                .fechaAutorizacion(LocalDateTime.now())
                .estado(Devolucion.Estado.aprobada)
                .observacion(total ? "Anulación total de la venta" : "Devolución parcial")
                .build();
        devolucion = devolucionRepository.save(devolucion);

        List<DetalleDevolucion> detallesDevolucion = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entrada : solicitado.entrySet()) {
            DetalleVenta detalle = detallesVenta.get(entrada.getKey());
            int cantidad = entrada.getValue();
            DetalleDevolucion.EstadoProducto estado = estados.get(detalle.getId());
            BigDecimal monto = detalle.getPrecioUnitarioVenta()
                    .multiply(BigDecimal.valueOf(cantidad))
                    .setScale(2, RoundingMode.HALF_UP);

            DetalleDevolucion detalleDevolucion = DetalleDevolucion.builder()
                    .devolucion(devolucion)
                    .detalleVenta(detalle)
                    .lote(detalle.getLote())
                    .cantidad(cantidad)
                    .estadoProducto(estado)
                    .montoDevuelto(monto)
                    .reponerStock(estado == DetalleDevolucion.EstadoProducto.apto)
                    .observacion("Estado informado: " + estado.name())
                    .build();
            detallesDevolucion.add(detalleDevolucion);

            int nuevaCantidadDevuelta = valorSeguro(detalle.getCantidadDevuelta()) + cantidad;
            detalle.setCantidadDevuelta(nuevaCantidadDevuelta);
            detalleVentaRepository.save(detalle);

            registrarMovimientoStock(devolucion, detalle, cantidad, estado);
        }
        detalleDevolucionRepository.saveAll(detallesDevolucion);

        procesarReintegro(devolucion, venta, montoTotal, autorizador, total);
        NotaCredito notaCredito = registrarNotaCredito(devolucion, venta, montoTotal);
        comprobanteEmisionService.emitirNotaCredito(devolucion, detallesDevolucion, notaCredito);

        if (total) {
            venta.setEstado(Venta.EstadoVenta.anulada);
            ventaRepository.save(venta);
        }

        auditar(devolucion, venta, montoTotal, solicitante, autorizador,
                total, notaCredito, detallesDevolucion);

        log.info("Devolución registrada. ID: {}, Venta: {}, Tipo: {}, Monto: {}",
                devolucion.getId(), venta.getId(), devolucion.getTipo(), montoTotal);

        return construirResponse(devolucion);
    }

    // ==============================
    // LISTADO Y DETALLE
    // ==============================

    @Override
    public DevolucionPaginaResponse listarDevoluciones(LocalDateTime inicio, LocalDateTime fin,
                                                       String estado, Integer productoId, Integer usuarioId,
                                                       int pagina, int tamano) {
        Devolucion.Estado estadoFiltro = parsearEstado(estado);
        int paginaSegura = Math.max(pagina, 0);
        int tamanoSeguro = tamano <= 0 ? TAMANO_DEFECTO : Math.min(tamano, TAMANO_MAXIMO);

        Specification<Devolucion> filtro = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (inicio != null && fin != null) {
                predicates.add(cb.between(root.get("fecha"), inicio, fin));
            } else if (inicio != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("fecha"), inicio));
            } else if (fin != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("fecha"), fin));
            }
            if (estadoFiltro != null) {
                predicates.add(cb.equal(root.get("estado"), estadoFiltro));
            }
            if (usuarioId != null) {
                predicates.add(cb.or(
                        cb.equal(root.get("usuarioSolicitante").get("id"), usuarioId),
                        cb.equal(root.get("usuarioAutorizador").get("id"), usuarioId)));
            }
            if (productoId != null) {
                Subquery<Integer> subquery = query.subquery(Integer.class);
                Root<DetalleDevolucion> dd = subquery.from(DetalleDevolucion.class);
                subquery.select(dd.get("devolucion").get("id"));
                subquery.where(cb.equal(
                        dd.get("detalleVenta").get("lote").get("producto").get("id"), productoId));
                predicates.add(root.get("id").in(subquery));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Devolucion> resultado = devolucionRepository.findAll(filtro,
                PageRequest.of(paginaSegura, tamanoSeguro, Sort.by(Sort.Direction.DESC, "fecha")));

        List<DevolucionResponse> contenido = new ArrayList<>();
        for (Devolucion devolucion : resultado.getContent()) {
            contenido.add(construirResponse(devolucion));
        }

        return DevolucionPaginaResponse.builder()
                .contenido(contenido)
                .totalRegistros(resultado.getTotalElements())
                .pagina(resultado.getNumber())
                .tamano(resultado.getSize())
                .totalPaginas(resultado.getTotalPages())
                .build();
    }

    @Override
    public DevolucionResponse obtenerDevolucionPorId(Integer id) {
        Devolucion devolucion = devolucionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Devolución con ID " + id + " no encontrada."));
        return construirResponse(devolucion);
    }

    // ==============================
    // LÓGICA INTERNA
    // ==============================

    private void registrarMovimientoStock(Devolucion devolucion, DetalleVenta detalle,
                                          int cantidad, DetalleDevolucion.EstadoProducto estado) {
        var usuario = devolucion.getUsuarioAutorizador() != null
                ? devolucion.getUsuarioAutorizador() : devolucion.getUsuarioSolicitante();

        if (estado == DetalleDevolucion.EstadoProducto.apto) {
            // RF36: se repone en las mismas ubicaciones de las que salió la venta.
            reponerEnUbicaciones(devolucion, detalle, cantidad, usuario);
        } else {
            // DAÑADO o VENCIDO: se registra merma y no se repone stock.
            registrarMovimiento(devolucion, detalle.getLote(), usuario, cantidad,
                    MovimientoStock.TipoMovimiento.merma,
                    "Devolución " + estado.name().toUpperCase()
                            + " (merma) - Venta ID: " + devolucion.getVenta().getId());
        }
    }

    private void reponerEnUbicaciones(Devolucion devolucion, DetalleVenta detalle, int cantidad,
                                      Usuario usuario) {
        int restante = cantidad;
        String motivo = "Devolución APTO - Venta ID: " + devolucion.getVenta().getId();

        List<DetalleVentaUbicacion> asignaciones =
                detalleVentaUbicacionRepository.findByDetalleVentaId(detalle.getId());
        for (DetalleVentaUbicacion asignacion : asignaciones) {
            if (restante == 0) {
                break;
            }
            int reponer = Math.min(asignacion.getCantidad(), restante);
            if (reponer <= 0) {
                continue;
            }
            Integer ubicacionDestino = resolverUbicacionDevolucion(asignacion);
            loteStockService.ingresar(asignacion.getLote().getId(),
                    ubicacionDestino, reponer, motivo);
            registrarMovimiento(devolucion, asignacion.getLote(), usuario, reponer,
                    MovimientoStock.TipoMovimiento.devolucion, motivo);
            restante -= reponer;
        }

        if (restante > 0) {
            // Ventas previas a RF36 sin trazabilidad por ubicación: ubicación por defecto.
            loteStockService.ingresar(detalle.getLote().getId(), null, restante, motivo);
            registrarMovimiento(devolucion, detalle.getLote(), usuario, restante,
                    MovimientoStock.TipoMovimiento.devolucion, motivo);
        }
    }

    /**
     * Usa la ubicación original de la venta solo si sigue activa y respeta la
     * cadena de frío; en caso contrario devuelve {@code null} para que
     * LoteStockService resuelva la ubicación por defecto del tipo correcto.
     */
    private Integer resolverUbicacionDevolucion(DetalleVentaUbicacion asignacion) {
        Ubicacion ubicacion = asignacion.getUbicacion();
        if (ubicacion == null || !Boolean.TRUE.equals(ubicacion.getActiva())) {
            return null;
        }
        boolean requiereFrio = Boolean.TRUE.equals(
                asignacion.getLote().getProducto().getRequiereCadenaFrio());
        if (requiereFrio && ubicacion.getTipo() != Ubicacion.TipoUbicacion.REFRIGERADO) {
            return null;
        }
        return ubicacion.getId();
    }

    private void registrarMovimiento(Devolucion devolucion,
                                     com.example.proyecto.app.entity.Lote lote,
                                     Usuario usuario, int cantidad,
                                     MovimientoStock.TipoMovimiento tipo, String observacion) {
        movimientoStockRepository.save(MovimientoStock.builder()
                .lote(lote)
                .usuario(usuario)
                .tipoMovimiento(tipo)
                .cantidad(cantidad)
                .costoUnitario(lote.getPrecioCompra())
                .referenciaId(devolucion.getVenta().getId())
                .devolucionId(devolucion.getId())
                .observacion(observacion)
                .build());
    }

    /**
     * Reparte el monto a devolver entre los medios de pago originales en la
     * misma proporción y ajusta el último medio para cuadrar exactamente.
     * Solo el efectivo no simulado genera egreso en la caja física.
     */
    private void procesarReintegro(Devolucion devolucion, Venta venta, BigDecimal montoTotal,
                                   Usuario autorizador, boolean total) {
        List<VentaPago> originales = ventaPagoRepository.findByVentaId(venta.getId()).stream()
                .filter(p -> p.getEstado() == VentaPago.EstadoPago.CONFIRMADO)
                .toList();

        List<Venta.MedioPago> medios = new ArrayList<>();
        List<BigDecimal> montosOriginales = new ArrayList<>();
        List<Boolean> simulados = new ArrayList<>();

        if (originales.isEmpty()) {
            medios.add(venta.getMedioPago());
            montosOriginales.add(venta.getTotal() == null ? montoTotal : venta.getTotal());
            simulados.add(false);
        } else {
            for (VentaPago pago : originales) {
                medios.add(pago.getMedioPago());
                montosOriginales.add(pago.getMonto());
                simulados.add(Boolean.TRUE.equals(pago.getEsSimulado()));
            }
        }

        BigDecimal totalOriginal = montosOriginales.stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalOriginal.compareTo(BigDecimal.ZERO) <= 0) {
            totalOriginal = montoTotal;
        }

        int n = medios.size();
        BigDecimal[] partes = new BigDecimal[n];
        BigDecimal acumulado = BigDecimal.ZERO;
        for (int i = 0; i < n; i++) {
            BigDecimal parte;
            if (i == n - 1) {
                parte = montoTotal.subtract(acumulado);
            } else {
                parte = montoTotal.multiply(montosOriginales.get(i))
                        .divide(totalOriginal, 2, RoundingMode.HALF_UP);
            }
            if (parte.compareTo(BigDecimal.ZERO) < 0) {
                parte = BigDecimal.ZERO;
            }
            partes[i] = parte;
            acumulado = acumulado.add(parte);
        }

        BigDecimal efectivoFisico = BigDecimal.ZERO;
        List<DevolucionPago> pagos = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (partes[i].compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            boolean simulado = simulados.get(i);
            pagos.add(DevolucionPago.builder()
                    .devolucion(devolucion)
                    .medioPago(medios.get(i))
                    .monto(partes[i])
                    .esSimulado(simulado)
                    .build());
            if (medios.get(i) == Venta.MedioPago.efectivo && !simulado) {
                efectivoFisico = efectivoFisico.add(partes[i]);
            }
        }
        devolucionPagoRepository.saveAll(pagos);

        if (efectivoFisico.compareTo(BigDecimal.ZERO) > 0) {
            Caja caja = cajaRepository.findFirstByEstadoOrderByFechaAperturaDesc(Caja.EstadoCaja.abierta)
                    .orElseThrow(() -> new CajaCerradaException(
                            "No hay una caja abierta para registrar el egreso en efectivo de la devolución."));

            movimientoCajaRepository.save(MovimientoCaja.builder()
                    .caja(caja)
                    .usuario(autorizador)
                    .fecha(LocalDateTime.now())
                    .tipoMovimiento(total
                            ? MovimientoCaja.TipoMovimiento.anulacion
                            : MovimientoCaja.TipoMovimiento.devolucion)
                    .monto(efectivoFisico)
                    .descripcion("Egreso por " + (total ? "anulación" : "devolución")
                            + " de venta ID: " + venta.getId())
                    .referenciaId(devolucion.getId())
                    .build());
        }
    }

    private NotaCredito registrarNotaCredito(Devolucion devolucion, Venta venta, BigDecimal monto) {
        NotaCredito nota = notaCreditoRepository.saveAndFlush(NotaCredito.builder()
                .venta(venta)
                .devolucion(devolucion)
                .monto(monto)
                .fecha(LocalDateTime.now())
                .estado(ESTADO_NOTA_CREDITO)
                .pendienteEmisionElectronica(true)
                .build());
        nota.setNumero(String.format("NC-%08d", nota.getId()));
        return notaCreditoRepository.save(nota);
    }

    private void auditar(Devolucion devolucion, Venta venta, BigDecimal montoTotal,
                          Usuario solicitante, Usuario autorizador, boolean total,
                          NotaCredito notaCredito, List<DetalleDevolucion> detalles) {
        String tipo = total ? "TOTAL" : "PARCIAL";
        String referencia = "DEVOLUCION:" + devolucion.getId();

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.DEVOLUCION, "DEVOLUCIONES",
                "Solicitud de devolución " + tipo + " de la venta ID " + venta.getId()
                        + " - Motivo: " + devolucion.getMotivo(),
                null, "monto=" + montoTotal + ", solicitante=" + solicitante.getUsuario(), referencia);

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.DEVOLUCION, "DEVOLUCIONES",
                "Autorización de devolución por " + autorizador.getUsuario()
                        + " - Motivo: " + devolucion.getMotivo(),
                "estado=pendiente", "estado=aprobada", referencia);

        StringBuilder items = new StringBuilder();
        for (DetalleDevolucion detalle : detalles) {
            if (items.length() > 0) {
                items.append(" | ");
            }
            items.append(detalle.getDetalleVenta().getLote().getProducto().getNombre())
                    .append(" x").append(detalle.getCantidad())
                    .append(" (").append(detalle.getEstadoProducto().name()).append(")");
        }

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.DEVOLUCION, "DEVOLUCIONES",
                "Ejecución de devolución " + tipo + " de la venta ID " + venta.getId()
                        + " - Motivo: " + devolucion.getMotivo()
                        + " - Nota de crédito: " + notaCredito.getNumero(),
                null, "monto=" + montoTotal + ", items=" + items, referencia);
    }

    private BigDecimal calcularMonto(Venta venta, Map<Integer, Integer> solicitado) {
        BigDecimal total = BigDecimal.ZERO;
        if (venta.getDetalles() == null) {
            return total;
        }
        for (DetalleVenta detalle : venta.getDetalles()) {
            Integer cantidad = solicitado.get(detalle.getId());
            if (cantidad == null || cantidad <= 0) {
                continue;
            }
            total = total.add(detalle.getPrecioUnitarioVenta()
                    .multiply(BigDecimal.valueOf(cantidad)));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private Usuario autorizar(Usuario solicitante, DevolucionRequest request) {
        String contrasena = request.getContrasenaAutorizador();
        if (esAdmin(solicitante)) {
            if (!passwordEncoder.matches(contrasena, solicitante.getContrasena())) {
                throw new PermisoDenegadoException("La contraseña del administrador no es válida.");
            }
            return solicitante;
        }

        String usuarioAdmin = request.getUsuarioAutorizador();
        if (usuarioAdmin == null || usuarioAdmin.isBlank()) {
            throw new PermisoDenegadoException(
                    "Se requiere un usuario administrador autorizador para aprobar la devolución.");
        }
        Usuario autorizador = usuarioRepository.findByUsuarioWithRol(usuarioAdmin.trim())
                .orElseThrow(() -> new PermisoDenegadoException(
                        "El usuario autorizador no existe o no está habilitado."));
        if (!Boolean.TRUE.equals(autorizador.getActivo()) || !esAdmin(autorizador)) {
            throw new PermisoDenegadoException("El usuario autorizador no tiene rol de administrador.");
        }
        if (!passwordEncoder.matches(contrasena, autorizador.getContrasena())) {
            throw new PermisoDenegadoException("La contraseña del administrador no es válida.");
        }
        return autorizador;
    }

    private boolean esAdmin(Usuario usuario) {
        return usuario.getRol() != null && usuario.getRol().getNombre() != null
                && "admin".equalsIgnoreCase(usuario.getRol().getNombre());
    }

    private DetalleDevolucion.EstadoProducto normalizarEstado(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new ParametroInvalidoException("El estado del producto es obligatorio.");
        }
        String normalizado = valor.trim().toUpperCase()
                .replace("Ñ", "N")
                .replace("Á", "A")
                .replace("É", "E")
                .replace("Í", "I")
                .replace("Ó", "O")
                .replace("Ú", "U");
        return switch (normalizado) {
            case "APTO" -> DetalleDevolucion.EstadoProducto.apto;
            case "DANADO", "DAÑADO" -> DetalleDevolucion.EstadoProducto.danado;
            case "VENCIDO" -> DetalleDevolucion.EstadoProducto.vencido;
            default -> throw new ParametroInvalidoException(
                    "Estado de producto no válido: " + valor + ". Use APTO, DANADO o VENCIDO.");
        };
    }

    private int obtenerDiasLimite() {
        String valor = parametroSistemaService.obtenerValorPorClave(CLAVE_DIAS_LIMITE);
        if (valor == null || valor.isBlank()) {
            return DIAS_LIMITE_DEFECTO;
        }
        try {
            int dias = Integer.parseInt(valor.trim());
            return dias > 0 ? dias : DIAS_LIMITE_DEFECTO;
        } catch (NumberFormatException e) {
            log.warn("Valor inválido para '{}': {}. Se usan {} días por defecto",
                    CLAVE_DIAS_LIMITE, valor, DIAS_LIMITE_DEFECTO);
            return DIAS_LIMITE_DEFECTO;
        }
    }

    private long diasTranscurridos(Venta venta) {
        LocalDateTime referencia = venta.getFecha() != null ? venta.getFecha() : venta.getCreatedAt();
        if (referencia == null) {
            return 0;
        }
        long dias = ChronoUnit.DAYS.between(referencia.toLocalDate(), LocalDate.now());
        return Math.max(0, dias);
    }

    private Devolucion.Estado parsearEstado(String estado) {
        if (estado == null || estado.isBlank()) {
            return null;
        }
        try {
            return Devolucion.Estado.valueOf(estado.trim().toLowerCase());
        } catch (IllegalArgumentException e) {
            throw new ParametroInvalidoException(
                    "Estado de devolución no válido: " + estado + ". Use pendiente, aprobada o rechazada.");
        }
    }

    private int valorSeguro(Integer valor) {
        return valor == null ? 0 : valor;
    }

    private void validarRequest(DevolucionRequest request) {
        if (request == null) {
            throw new ParametroInvalidoException("La solicitud de devolución es obligatoria.");
        }
        if (request.getVentaId() == null) {
            throw new ParametroInvalidoException("La venta es obligatoria.");
        }
        if (request.getMotivo() == null || request.getMotivo().isBlank()) {
            throw new ParametroInvalidoException("El motivo de la devolución es obligatorio.");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new ParametroInvalidoException("Debe indicar al menos un producto a devolver.");
        }
    }

    private DevolucionResponse construirResponse(Devolucion devolucion) {
        List<DetalleDevolucion> detalles = detalleDevolucionRepository
                .findByDevolucionId(devolucion.getId());
        List<DevolucionDetalleResponse> detallesResponse = new ArrayList<>();
        for (DetalleDevolucion detalle : detalles) {
            var lote = detalle.getLote();
            detallesResponse.add(DevolucionDetalleResponse.builder()
                    .id(detalle.getId())
                    .detalleVentaId(detalle.getDetalleVenta().getId())
                    .productoId(lote.getProducto().getId())
                    .productoNombre(lote.getProducto().getNombre())
                    .loteId(lote.getId())
                    .lote(lote.getLote())
                    .cantidad(detalle.getCantidad())
                    .estadoProducto(detalle.getEstadoProducto().name().toUpperCase())
                    .montoDevuelto(detalle.getMontoDevuelto())
                    .destino(Boolean.TRUE.equals(detalle.getReponerStock()) ? "STOCK" : "MERMA")
                    .build());
        }

        List<DevolucionPagoResponse> pagosResponse = new ArrayList<>();
        for (DevolucionPago pago : devolucionPagoRepository.findByDevolucionId(devolucion.getId())) {
            pagosResponse.add(DevolucionPagoResponse.builder()
                    .id(pago.getId())
                    .medioPago(pago.getMedioPago())
                    .monto(pago.getMonto())
                    .esSimulado(pago.getEsSimulado())
                    .build());
        }

        Optional<NotaCredito> nota = notaCreditoRepository.findByDevolucionId(devolucion.getId());
        NotaCreditoDevolucionResponse notaResponse = nota
                .map(n -> NotaCreditoDevolucionResponse.builder()
                        .id(n.getId())
                        .numero(n.getNumero())
                        .monto(n.getMonto())
                        .fecha(n.getFecha())
                        .estado(n.getEstado())
                        .pendienteEmisionElectronica(n.getPendienteEmisionElectronica())
                        .build())
                .orElse(null);

        return DevolucionResponse.builder()
                .id(devolucion.getId())
                .ventaId(devolucion.getVenta().getId())
                .fecha(devolucion.getFecha())
                .tipo(devolucion.getTipo() == Devolucion.Tipo.anulacion ? "TOTAL" : "PARCIAL")
                .motivo(devolucion.getMotivo())
                .montoDevuelto(devolucion.getMontoDevuelto())
                .usuarioSolicitanteId(devolucion.getUsuarioSolicitante().getId())
                .usuarioSolicitanteNombre(devolucion.getUsuarioSolicitante().getUsuario())
                .usuarioAutorizadorId(devolucion.getUsuarioAutorizador() != null
                        ? devolucion.getUsuarioAutorizador().getId() : null)
                .usuarioAutorizadorNombre(devolucion.getUsuarioAutorizador() != null
                        ? devolucion.getUsuarioAutorizador().getUsuario() : null)
                .fechaAutorizacion(devolucion.getFechaAutorizacion())
                .estado(devolucion.getEstado() != null
                        ? devolucion.getEstado().name().toUpperCase() : null)
                .observacion(devolucion.getObservacion())
                .notaCredito(notaResponse)
                .detalles(detallesResponse)
                .pagos(pagosResponse)
                .build();
    }
}
