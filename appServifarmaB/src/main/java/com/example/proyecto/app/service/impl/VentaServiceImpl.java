package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.DetalleVentaRequest;
import com.example.proyecto.app.dto.request.PagoVentaRequest;
import com.example.proyecto.app.dto.request.VentaRequest;
import com.example.proyecto.app.dto.response.CobroPagoResponse;
import com.example.proyecto.app.dto.response.ComprobanteResponse;
import com.example.proyecto.app.dto.response.ComprobanteResumenResponse;
import com.example.proyecto.app.dto.response.DetalleVentaResponse;
import com.example.proyecto.app.dto.response.PickingLineaResponse;
import com.example.proyecto.app.dto.response.PickingPlanResponse;
import com.example.proyecto.app.dto.response.VentaResponse;
import com.example.proyecto.app.entity.*;
import com.example.proyecto.app.exception.*;
import com.example.proyecto.app.mapper.DetalleVentaMapper;
import com.example.proyecto.app.mapper.VentaMapper;
import com.example.proyecto.app.repository.*;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ComprobanteEmisionService;
import com.example.proyecto.app.service.InventarioService;
import com.example.proyecto.app.service.PasarelaPagoService;
import com.example.proyecto.app.service.PickingService;
import com.example.proyecto.app.service.VentaPagoService;
import com.example.proyecto.app.service.VentaService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VentaServiceImpl implements VentaService {

    private static final Logger log = LoggerFactory.getLogger(VentaServiceImpl.class);

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final CajaRepository cajaRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final ProductoRepository productoRepository;
    private final InventarioService inventarioService;
    private final VentaMapper ventaMapper;
    private final DetalleVentaMapper detalleVentaMapper;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final PasarelaPagoService pasarelaPagoService;
    private final VentaPagoService ventaPagoService;
    private final ComprobanteEmisionService comprobanteEmisionService;
    private final PickingService pickingService;
    private final LoteRepository loteRepository;
    private final UbicacionRepository ubicacionRepository;
    private final DetalleVentaUbicacionRepository detalleVentaUbicacionRepository;

    // ==============================
    // OPERACIÓN PRINCIPAL: REGISTRAR VENTA
    // ==============================

    @Override
    @Transactional
    public VentaResponse registrarVenta(VentaRequest request) {
        log.info("Iniciando registro de venta para usuario ID: {}", request.getUsuarioId());

        // 1. Validar que la caja esté abierta
        Caja caja = cajaRepository.findFirstByEstadoOrderByFechaAperturaDesc(Caja.EstadoCaja.abierta)
                .orElseThrow(() -> new CajaCerradaException("No hay una caja abierta. No se puede registrar la venta."));

        // 2. Validar el usuario
        Usuario usuario = usuarioRepository.findById(request.getUsuarioId())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario con ID " + request.getUsuarioId() + " no encontrado."));

        // 3. Validar el cliente (opcional)
        Cliente cliente = null;
        if (request.getClienteId() != null) {
            cliente = clienteRepository.findById(request.getClienteId())
                    .orElseThrow(() -> new ResourceNotFoundException("Cliente con ID " + request.getClienteId() + " no encontrado."));
        }

        // 4. Validar que haya al menos un detalle en la venta
        if (request.getDetalles() == null || request.getDetalles().isEmpty()) {
            throw new ParametroInvalidoException("La venta debe tener al menos un producto.");
        }

        // 4.1. Resolver el medio de pago de cabecera (un solo pago o pagos RF35)
        List<PagoVentaRequest> pagos = request.getPagos();
        if ((pagos == null || pagos.isEmpty()) && request.getMedioPago() == null) {
            throw new ParametroInvalidoException("El medio de pago es obligatorio.");
        }
        Venta.MedioPago medioPagoCabecera = request.getMedioPago() != null
                ? request.getMedioPago()
                : pagos.get(0).getMedioPago();
        if (medioPagoCabecera == null) {
            throw new ParametroInvalidoException("El medio de pago es obligatorio.");
        }

        // 5. Crear la venta (cabecera)
        Venta venta = Venta.builder()
                .fecha(LocalDateTime.now())
                .usuario(usuario)
                .cliente(cliente)
                .medioPago(medioPagoCabecera)
                .codigoAutorizacion(request.getCodigoAutorizacion())
                .caja(caja)
                .estado(Venta.EstadoVenta.completada)
                .total(BigDecimal.ZERO) // Se calculará después
                .build();

        // Guardar la venta para obtener un ID (necesario para los detalles)
        Venta savedVenta = ventaRepository.save(venta);
        log.debug("Venta cabecera guardada con ID: {}", savedVenta.getId());

        // 6. Procesar los detalles, calcular total y descontar stock
        BigDecimal totalVenta = BigDecimal.ZERO;
        List<DetalleVenta> detallesGuardados = new ArrayList<>();

        for (DetalleVentaRequest detalleReq : request.getDetalles()) {
            // Validar producto
            Producto producto = productoRepository.findById(detalleReq.getProductoId())
                    .orElseThrow(() -> new ResourceNotFoundException("Producto con ID " + detalleReq.getProductoId() + " no encontrado."));

            // Planificar picking FEFO por ubicación (RF36) y validar stock
            PickingPlanResponse plan = pickingService.planificar(
                    producto.getId(), detalleReq.getCantidad());
            if (!Boolean.TRUE.equals(plan.getSuficiente())
                    || plan.getLineas() == null || plan.getLineas().isEmpty()) {
                throw new StockInsuficienteException(
                        "Stock insuficiente para el producto: " + producto.getNombre() +
                        ". Disponible: " + plan.getCantidadDisponible()
                        + ", solicitado: " + detalleReq.getCantidad()
                );
            }

            // El detalle referencia el lote principal (primera asignación FEFO);
            // la trazabilidad completa por ubicación se guarda aparte.
            Lote lote = loteRepository.findById(plan.getLineas().get(0).getLoteId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Lote no encontrado con ID: " + plan.getLineas().get(0).getLoteId()));

            // Calcular subtotal
            BigDecimal subtotal = lote.getPrecioVenta().multiply(BigDecimal.valueOf(detalleReq.getCantidad()));
            totalVenta = totalVenta.add(subtotal);

            // Crear detalle de venta
            DetalleVenta detalle = DetalleVenta.builder()
                    .venta(savedVenta)
                    .lote(lote)
                    .cantidad(detalleReq.getCantidad())
                    .precioUnitarioVenta(lote.getPrecioVenta())
                    .precioCompraUnitario(lote.getPrecioCompra())
                    .build();

            detallesGuardados.add(detalle);
        }

        // 6.1. Validar los pagos de la venta (RF35)
        validarPagos(request, totalVenta, savedVenta.getId());

        // 7. Guardar todos los detalles de una vez
        detalleVentaRepository.saveAll(detallesGuardados);
        log.debug("Se guardaron {} detalles para la venta ID: {}", detallesGuardados.size(), savedVenta.getId());

        // 8. Actualizar el total de la venta y guardar
        savedVenta.setTotal(totalVenta);
        Venta ventaFinal = ventaRepository.save(savedVenta);

        // 9. Descontar el stock aplicando FEFO por lote y prioridad por
        // ubicación (RF36), guardando la trazabilidad de cada asignación.
        List<PickingLineaResponse> planUbicaciones = new ArrayList<>();
        for (DetalleVenta detalle : detallesGuardados) {
            Integer productoId = detalle.getLote().getProducto().getId();
            List<PickingLineaResponse> lineas = pickingService.descontarFEFO(
                    productoId, detalle.getCantidad(), "Venta ID: " + ventaFinal.getId());
            for (PickingLineaResponse linea : lineas) {
                detalleVentaUbicacionRepository.save(DetalleVentaUbicacion.builder()
                        .detalleVenta(detalle)
                        .lote(loteRepository.getReferenceById(linea.getLoteId()))
                        .ubicacion(ubicacionRepository.getReferenceById(linea.getUbicacionId()))
                        .cantidad(linea.getCantidad())
                        .build());
                planUbicaciones.add(linea);
            }
        }

        // 10. Registrar los pagos de la venta (RF35)
        registrarPagos(ventaFinal, request, totalVenta);

        // 11. Emitir el comprobante electrónico dentro de la misma transacción (RF33)
        ComprobanteElectronico.TipoComprobante tipoComprobante = request.getComprobanteTipo() != null
                ? request.getComprobanteTipo()
                : ComprobanteElectronico.TipoComprobante.BOLETA;
        ComprobanteResponse comprobante = comprobanteEmisionService.emitir(
                ventaFinal, detallesGuardados, tipoComprobante, request.getClienteComprobante());

        log.info("Venta registrada exitosamente. ID: {}, Total: {}", ventaFinal.getId(), totalVenta);

        // ==============================================================
        // REGISTRO EN AUDITORÍA (T7)
        // ==============================================================
        try {
            String clienteInfo = (cliente != null) ? " - Cliente: " + cliente.getNombre() : " - Cliente: General";
            String detalle = String.format(
                    "Venta ID: %d - Total: S/ %.2f - Usuario: %s %s - Pago: %s",
                    ventaFinal.getId(),
                    totalVenta,
                    usuario.getUsuario(),
                    clienteInfo,
                    medioPagoCabecera.name()
            );
            
            // Llamamos a nuestro nuevo método de auditoría
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.VENTA_REGISTRADA, "VENTAS", detalle,
                    null, "total=" + totalVenta + ", estado=completada",
                    "VENTA:" + ventaFinal.getId());

        } catch (Exception e) {
            log.error("Error al registrar evento de auditoría para venta: {}", e.getMessage());
        }

        VentaResponse respuesta = ventaMapper.toResponse(ventaFinal);
        respuesta.setComprobante(ComprobanteResumenResponse.builder()
                .id(comprobante.getId())
                .ventaId(comprobante.getVentaId())
                .tipo(comprobante.getTipo())
                .tipoCodigo(comprobante.getTipoCodigo())
                .serie(comprobante.getSerie())
                .correlativo(comprobante.getCorrelativo())
                .numeroCompleto(comprobante.getNumeroCompleto())
                .fechaEmision(comprobante.getFechaEmision())
                .total(comprobante.getTotal())
                .estado(comprobante.getEstado())
                .estadoEnvio(comprobante.getEstadoEnvio())
                .build());
        respuesta.setPlanUbicaciones(planUbicaciones);
        return respuesta;
    }

    // ==============================
    // ANULACIÓN DE VENTAS
    // ==============================

    @Override
    @Transactional
    public void anularVenta(Integer id) {
        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Venta con ID " + id + " no encontrada."));

        if (venta.getEstado() == Venta.EstadoVenta.anulada) {
            throw new VentaAnuladaException("La venta ya se encuentra anulada.");
        }

        venta.setEstado(Venta.EstadoVenta.anulada);
        ventaRepository.save(venta);

        log.info("Venta anulada: ID {}", id);

        // ==============================================================
        // REGISTRO EN AUDITORÍA (T7)
        // ==============================================================
        try {
            String detalle = String.format(
                    "Se anuló la Venta ID: %d - Monto: S/ %.2f",
                    id,
                    venta.getTotal()
            );

            // Llamamos a nuestro nuevo método de auditoría
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.VENTA_ANULADA, "VENTAS", detalle,
                    "estado=completada", "estado=anulada", "VENTA:" + id);

        } catch (Exception e) {
            log.error("Error al registrar evento de auditoría para anulación de venta: {}", e.getMessage());
        }
    }

    // ==============================
    // CONSULTAS DE VENTAS
    // ==============================

    @Override
    public VentaResponse obtenerVentaPorId(Integer id) {
        Venta venta = ventaRepository.findByIdWithDetalles(id)
                .orElseThrow(() -> new ResourceNotFoundException("Venta con ID " + id + " no encontrada."));
        return ventaMapper.toResponse(venta);
    }

    @Override
    public List<VentaResponse> listarTodas() {
        return ventaRepository.findAll().stream()
                .map(ventaMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<VentaResponse> listarPorCliente(Integer clienteId) {
        if (!clienteRepository.existsById(clienteId)) {
            throw new ResourceNotFoundException("Cliente con ID " + clienteId + " no encontrado.");
        }
        return ventaRepository.findByClienteId(clienteId).stream()
                .map(ventaMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<VentaResponse> listarPorUsuario(Integer usuarioId) {
        if (!usuarioRepository.existsById(usuarioId)) {
            throw new ResourceNotFoundException("Usuario con ID " + usuarioId + " no encontrado.");
        }
        return ventaRepository.findByUsuarioId(usuarioId).stream()
                .map(ventaMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<VentaResponse> listarPorFecha(LocalDateTime inicio, LocalDateTime fin) {
        if (inicio == null || fin == null) {
            throw new IllegalArgumentException("Las fechas de inicio y fin son obligatorias.");
        }
        if (inicio.isAfter(fin)) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la fecha de fin.");
        }
        return ventaRepository.findByFechaBetween(inicio, fin).stream()
                .map(ventaMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<VentaResponse> listarPorMedioPago(Venta.MedioPago medioPago) {
        return ventaRepository.findByMedioPago(medioPago).stream()
                .map(ventaMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<VentaResponse> listarPorEstado(Venta.EstadoVenta estado) {
        return ventaRepository.findByEstado(estado).stream()
                .map(ventaMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<VentaResponse> listarUltimasVentas(int limite) {
        return ventaRepository.findTopVentasRecientes(Venta.EstadoVenta.completada).stream()
                .limit(limite)
                .map(ventaMapper::toResponse)
                .collect(Collectors.toList());
    }

    // ==============================
    // CONSULTAS DE AGREGACIÓN
    // ==============================

    @Override
    public BigDecimal obtenerTotalVentasPorPeriodo(LocalDateTime inicio, LocalDateTime fin) {
        if (inicio == null || fin == null) {
            throw new IllegalArgumentException("Las fechas de inicio y fin son obligatorias.");
        }
        if (inicio.isAfter(fin)) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la fecha de fin.");
        }
        return ventaRepository.sumTotalByFechaBetweenAndEstado(inicio, fin, Venta.EstadoVenta.completada);
    }

    @Override
    public List<Object[]> obtenerTotalVentasPorMedioPagoYPeriodo(LocalDateTime inicio, LocalDateTime fin) {
        if (inicio == null || fin == null) {
            throw new IllegalArgumentException("Las fechas de inicio y fin son obligatorias.");
        }
        if (inicio.isAfter(fin)) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la fecha de fin.");
        }
        throw new UnsupportedOperationException("Método pendiente de implementar: obtenerTotalVentasPorMedioPagoYPeriodo");
    }
    
    @Override
    public List<DetalleVentaResponse> obtenerDetallesVenta(Integer ventaId) {
        List<DetalleVenta> detalles = detalleVentaRepository.findByVentaId(ventaId);
        return detalles.stream()
                .map(detalleVentaMapper::toResponse)
                .collect(Collectors.toList());
    }
    
    @Override
    @Transactional
    public void eliminarVentasPorCliente(Integer clienteId) {
        List<Venta> ventas = ventaRepository.findByClienteId(clienteId);
        if (ventas.isEmpty()) {
            throw new ResourceNotFoundException("El cliente no tiene ventas para eliminar.");
        }

        String nombreCliente = "Cliente ID: " + clienteId;
        try {
            Cliente cliente = clienteRepository.findById(clienteId).orElse(null);
            if (cliente != null) {
                nombreCliente = cliente.getNombre();
            }
        } catch (Exception e) {
            // Ignorar
        }

        ventaRepository.deleteAll(ventas);
        log.info("Se eliminaron {} ventas del cliente ID: {}", ventas.size(), clienteId);

        // ==============================================================
        // REGISTRO EN AUDITORÍA (T7)
        // ==============================================================
        try {
            String detalle = String.format(
                    "Eliminación masiva de ventas - Cliente: %s - Cantidad de ventas: %d",
                    nombreCliente,
                    ventas.size()
            );

            // Llamamos a nuestro nuevo método de auditoría
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.ELIMINACION_MASIVA, "VENTAS", detalle,
                    "ventas=" + ventas.size(), "ventas=0", "CLIENTE:" + clienteId);

        } catch (Exception e) {
            log.error("Error al registrar evento de auditoría para eliminación de ventas: {}", e.getMessage());
        }
    }

    // ==============================
    // PAGOS DE LA VENTA (RF35)
    // ==============================

    /**
     * Valida los pagos de la venta: suma exacta sin tolerancia, vuelto solo en
     * efectivo y todos los pagos no efectivos en estado CONFIRMADO.
     */
    private void validarPagos(VentaRequest request, BigDecimal total, Integer ventaId) {
        List<PagoVentaRequest> pagos = request.getPagos();
        if (pagos == null || pagos.isEmpty()) {
            // Flujo legado de un solo pago: no se permite saltarse la pasarela si está activa.
            if (pasarelaPagoService.modoSimulacionActivo()
                    && request.getMedioPago() != Venta.MedioPago.efectivo) {
                throw new ParametroInvalidoException(
                        "Con la pasarela simulada activa, los pagos no efectivos deben "
                                + "iniciarse y confirmarse mediante /api/pagos-simulados.");
            }
            return;
        }

        BigDecimal totalNoEfectivo = BigDecimal.ZERO;
        BigDecimal totalEfectivo = BigDecimal.ZERO;

        for (PagoVentaRequest pago : pagos) {
            if (pago == null || pago.getMedioPago() == null) {
                throw new ParametroInvalidoException("Todos los pagos deben indicar un medio de pago.");
            }
            if (pago.getMonto() == null || pago.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ParametroInvalidoException("Todos los pagos deben tener un monto mayor a cero.");
            }

            if (pago.getMedioPago() == Venta.MedioPago.efectivo) {
                totalEfectivo = totalEfectivo.add(pago.getMonto());
                continue;
            }

            totalNoEfectivo = totalNoEfectivo.add(pago.getMonto());

            if (pago.getCobroId() != null) {
                CobroPagoResponse cobro = pasarelaPagoService.consultarEstado(pago.getCobroId());
                if (cobro.getEstado() != VentaPago.EstadoPago.CONFIRMADO) {
                    throw new ParametroInvalidoException(
                            "El cobro " + pago.getCobroId() + " no está CONFIRMADO (estado "
                                    + cobro.getEstado() + ").");
                }
                if (cobro.getMonto() == null || cobro.getMonto().compareTo(pago.getMonto()) != 0) {
                    throw new ParametroInvalidoException(
                            "El monto del cobro " + pago.getCobroId() + " no coincide con el pago informado.");
                }
                if (cobro.getMedioPago() != pago.getMedioPago()) {
                    throw new ParametroInvalidoException(
                            "El medio de pago del cobro " + pago.getCobroId() + " no coincide con el pago informado.");
                }
                if (cobro.getVentaId() != null && !cobro.getVentaId().equals(ventaId)) {
                    throw new DuplicadoException(
                            "El cobro " + pago.getCobroId() + " ya fue utilizado en otra venta (idempotencia).");
                }
            } else if (pasarelaPagoService.modoSimulacionActivo()) {
                throw new ParametroInvalidoException(
                        "El pago " + pago.getMedioPago() + " debe estar CONFIRMADO por la pasarela simulada "
                                + "(indique cobroId).");
            }
        }

        if (totalNoEfectivo.compareTo(total) > 0) {
            throw new ParametroInvalidoException(
                    "Los pagos no efectivos no pueden superar el total de la venta (el vuelto solo es en efectivo).");
        }

        BigDecimal totalPagado = totalNoEfectivo.add(totalEfectivo);
        if (totalEfectivo.compareTo(BigDecimal.ZERO) == 0) {
            if (totalPagado.compareTo(total) != 0) {
                throw new ParametroInvalidoException(
                        "La suma de los pagos debe ser exactamente igual al total de la venta.");
            }
        } else if (totalPagado.compareTo(total) < 0) {
            throw new ParametroInvalidoException(
                    "La suma de los pagos no cubre el total de la venta.");
        }
    }

    /**
     * Persiste los pagos de la venta. Los cobros simulados confirmados se vinculan;
     * el efectivo y los pagos manuales no simulados se registran como CONFIRMADO.
     */
    private void registrarPagos(Venta venta, VentaRequest request, BigDecimal total) {
        List<PagoVentaRequest> pagos = request.getPagos();
        LocalDateTime ahora = LocalDateTime.now();

        if (pagos == null || pagos.isEmpty()) {
            VentaPago pago = VentaPago.builder()
                    .venta(venta)
                    .medioPago(request.getMedioPago())
                    .monto(total)
                    .estado(VentaPago.EstadoPago.CONFIRMADO)
                    .esSimulado(false)
                    .codigoAutorizacion(request.getCodigoAutorizacion())
                    .fechaCreacion(ahora)
                    .fechaConfirmacion(ahora)
                    .build();
            ventaPagoService.guardar(pago);
            return;
        }

        BigDecimal totalNoEfectivo = pagos.stream()
                .filter(p -> p.getMedioPago() != Venta.MedioPago.efectivo)
                .map(PagoVentaRequest::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal restanteEfectivo = total.subtract(totalNoEfectivo);

        for (PagoVentaRequest pago : pagos) {
            if (pago.getMedioPago() == Venta.MedioPago.efectivo) {
                BigDecimal aplicado = pago.getMonto().min(restanteEfectivo);
                if (aplicado.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                restanteEfectivo = restanteEfectivo.subtract(aplicado);
                ventaPagoService.guardar(VentaPago.builder()
                        .venta(venta)
                        .medioPago(Venta.MedioPago.efectivo)
                        .monto(aplicado)
                        .estado(VentaPago.EstadoPago.CONFIRMADO)
                        .esSimulado(false)
                        .fechaCreacion(ahora)
                        .fechaConfirmacion(ahora)
                        .build());
                continue;
            }

            if (pago.getCobroId() != null) {
                ventaPagoService.vincularCobroAVenta(pago.getCobroId(), venta);
            } else {
                ventaPagoService.guardar(VentaPago.builder()
                        .venta(venta)
                        .medioPago(pago.getMedioPago())
                        .monto(pago.getMonto())
                        .estado(VentaPago.EstadoPago.CONFIRMADO)
                        .esSimulado(false)
                        .codigoAutorizacion(pago.getCodigoAutorizacion())
                        .fechaCreacion(ahora)
                        .fechaConfirmacion(ahora)
                        .build());
            }
        }
    }
}