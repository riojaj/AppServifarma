package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.AjusteIngresoLoteRequest;
import com.example.proyecto.app.dto.request.LoteRequest;
import com.example.proyecto.app.dto.request.RecepcionRequest;
import com.example.proyecto.app.dto.request.RegistroCompraRequest;
import com.example.proyecto.app.dto.response.LoteResponse;
import com.example.proyecto.app.dto.response.OrdenCompraResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Lote;
import com.example.proyecto.app.entity.MovimientoStock;
import com.example.proyecto.app.entity.MovimientoStock.TipoMovimiento;
import com.example.proyecto.app.entity.Producto;
import com.example.proyecto.app.entity.Proveedor;
import com.example.proyecto.app.entity.Usuario;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.DuplicadoException;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.mapper.LoteMapper;
import com.example.proyecto.app.repository.LoteRepository;
import com.example.proyecto.app.repository.ProductoRepository;
import com.example.proyecto.app.repository.ProveedorRepository;
import com.example.proyecto.app.repository.UsuarioRepository;
import com.example.proyecto.app.repository.MovimientoStockRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.LoteService;
import com.example.proyecto.app.service.LoteStockService;
import com.example.proyecto.app.service.OrdenCompraService;
import com.example.proyecto.app.util.FechaUtils;
import com.example.proyecto.app.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoteServiceImpl implements LoteService {

    private final LoteRepository loteRepository;
    private final ProductoRepository productoRepository;
    private final ProveedorRepository proveedorRepository;
    private final UsuarioRepository usuarioRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final LoteMapper loteMapper;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final SecurityUtils securityUtils;
    private final OrdenCompraService ordenCompraService;
    private final LoteStockService loteStockService;

    // ==============================
    // OPERACIONES CRUD BÁSICAS
    // ==============================

    @Override
    @Transactional
    public LoteResponse crearLote(LoteRequest request) {
        if (request.getProveedorId() == null) {
            throw new ParametroInvalidoException("Debe indicar el proveedor del ingreso.");
        }
        if (request.getProductoId() == null || request.getCantidad() == null || request.getCantidad() <= 0) {
            throw new ParametroInvalidoException("Debe indicar un producto y una cantidad mayor a cero.");
        }
        if (request.getPrecioCompra() == null || request.getPrecioCompra().signum() <= 0
                || request.getPrecioVenta() == null || request.getPrecioVenta().signum() <= 0) {
            throw new ParametroInvalidoException("Los precios de compra y venta deben ser mayores a cero.");
        }
        if (request.getFechaIngreso() == null || request.getFechaVencimiento() == null) {
            throw new ParametroInvalidoException("Las fechas de ingreso y vencimiento son obligatorias.");
        }
        if (request.getFechaVencimiento().isBefore(request.getFechaIngreso())) {
            throw new ParametroInvalidoException(
                    "La fecha de vencimiento no puede ser anterior a la fecha de ingreso.");
        }
        if (!FechaUtils.esFechaValidaNoFutura(request.getFechaIngreso())) {
            throw new ParametroInvalidoException("La fecha de ingreso no puede ser una fecha futura.");
        }
        if (!request.getFechaVencimiento().isAfter(LocalDate.now())) {
            throw new ParametroInvalidoException("La fecha de vencimiento debe ser una fecha futura.");
        }
        if (loteRepository.findByLote(request.getLote()).isPresent()) {
            throw new DuplicadoException("Ya existe un lote con el número: " + request.getLote());
        }

        RegistroCompraRequest.Linea linea = new RegistroCompraRequest.Linea();
        linea.setProductoId(request.getProductoId());
        linea.setCantidad(request.getCantidad());
        linea.setLote(request.getLote().trim());
        linea.setFechaVencimiento(request.getFechaVencimiento());
        linea.setCostoUnitario(request.getPrecioCompra());
        linea.setPrecioVenta(request.getPrecioVenta());

        RegistroCompraRequest compra = new RegistroCompraRequest();
        compra.setProveedorId(request.getProveedorId());
        compra.setNumeroFactura(request.getNumeroFactura() == null || request.getNumeroFactura().isBlank()
                ? null : request.getNumeroFactura().trim());
        compra.setLineas(List.of(linea));

        OrdenCompraResponse orden = ordenCompraService.crearCompra(compra);
        if (orden.getDetalles() == null || orden.getDetalles().isEmpty()
                || orden.getDetalles().get(0).getId() == null) {
            throw new BusinessException("No se pudo resolver la línea de la compra para registrar el ingreso.");
        }

        RecepcionRequest.Linea recepcionLinea = new RecepcionRequest.Linea();
        recepcionLinea.setDetalleId(orden.getDetalles().get(0).getId());
        recepcionLinea.setCantidadRecibida(request.getCantidad());
        recepcionLinea.setPrecioVenta(request.getPrecioVenta());
        RecepcionRequest recepcion = new RecepcionRequest();
        recepcion.setLineas(List.of(recepcionLinea));
        ordenCompraService.recepcionar(orden.getId(), recepcion);

        Lote guardado = loteRepository.findByLote(linea.getLote())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No se pudo obtener el lote registrado: " + linea.getLote()));
        log.info("Ingreso registrado por RF31 para el lote: {}", guardado.getLote());
        return loteMapper.toResponse(guardado);
    }

    @Override
    @Transactional
    public LoteResponse registrarAjusteIngreso(AjusteIngresoLoteRequest request) {
        if (request.getProductoId() == null || request.getCantidad() == null || request.getCantidad() <= 0) {
            throw new ParametroInvalidoException("Debe indicar un producto y una cantidad mayor a cero.");
        }
        if (request.getFechaVencimiento() == null || !request.getFechaVencimiento().isAfter(LocalDate.now())) {
            throw new ParametroInvalidoException("La fecha de vencimiento debe ser una fecha futura.");
        }
        if (request.getMotivo() == null || request.getMotivo().isBlank()) {
            throw new ParametroInvalidoException("El motivo del ajuste es obligatorio.");
        }
        if (request.getPrecioCompra() != null && request.getPrecioCompra().signum() < 0
                || request.getPrecioVenta() != null && request.getPrecioVenta().signum() < 0) {
            throw new ParametroInvalidoException("Los precios no pueden ser negativos.");
        }
        String numeroLote = request.getLote() == null ? null : request.getLote().trim();
        if (numeroLote == null || numeroLote.isEmpty()) {
            throw new ParametroInvalidoException("El número de lote es obligatorio.");
        }
        if (loteRepository.findByLote(numeroLote).isPresent()) {
            throw new DuplicadoException("Ya existe un lote con el número: " + numeroLote);
        }

        Producto producto = productoRepository.findById(request.getProductoId()).orElseThrow(
                () -> new ResourceNotFoundException("Producto con ID " + request.getProductoId() + " no encontrado."));
        BigDecimal precioCompra = request.getPrecioCompra() != null
                ? request.getPrecioCompra() : BigDecimal.ZERO;
        BigDecimal precioVenta = request.getPrecioVenta() != null
                ? request.getPrecioVenta()
                : (producto.getPrecioVentaActual() != null ? producto.getPrecioVentaActual() : BigDecimal.ZERO);

        Lote lote = Lote.builder()
                .producto(producto)
                .proveedor(null)
                .lote(numeroLote)
                .numeroFactura(null)
                .fechaIngreso(LocalDate.now())
                .fechaVencimiento(request.getFechaVencimiento())
                .cantidad(request.getCantidad())
                .precioCompra(precioCompra)
                .precioVenta(precioVenta)
                .estado(Lote.EstadoLote.activo)
                .build();
        Lote guardado = loteRepository.save(lote);
        loteStockService.asegurarSaldoInicial(guardado.getId());

        Usuario usuario = securityUtils.getUsuarioAutenticado();
        movimientoStockRepository.save(MovimientoStock.builder()
                .lote(guardado)
                .usuario(usuario)
                .tipoMovimiento(TipoMovimiento.ajuste)
                .cantidad(request.getCantidad())
                .costoUnitario(precioCompra)
                .observacion(request.getMotivo().trim())
                .build());

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.AJUSTE_STOCK, "INVENTARIO",
                "Ingreso sin proveedor: " + numeroLote + " - " + producto.getNombre(),
                null,
                "cantidad=" + guardado.getCantidad() + ", motivo=" + request.getMotivo().trim(),
                "LOTE:" + guardado.getId());

        return loteMapper.toResponse(guardado);
    }

    @Override
    @Transactional
    public LoteResponse actualizarLote(Integer id, LoteRequest request) {
        // 1. Verificar que el lote existe
        Lote lote = loteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lote con ID " + id + " no encontrado."));

        // 2. Validar que el producto exista (si se cambia)
        Producto producto;
        if (!lote.getProducto().getId().equals(request.getProductoId())) {
            producto = productoRepository.findById(request.getProductoId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Producto con ID " + request.getProductoId() + " no encontrado."));
        } else {
            producto = lote.getProducto();
        }

        // 3. Validar que el proveedor exista (si se cambia)
        Proveedor proveedor;
        if (request.getProveedorId() != null
                && (lote.getProveedor() == null
                || !Objects.equals(lote.getProveedor().getId(), request.getProveedorId()))) {
            proveedor = proveedorRepository.findById(request.getProveedorId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Proveedor con ID " + request.getProveedorId() + " no encontrado."));
        } else if (request.getProveedorId() == null) {
            proveedor = null;
        } else {
            proveedor = lote.getProveedor();
        }

        // 4. Validar fechas
        if (request.getFechaVencimiento().isBefore(request.getFechaIngreso())) {
            throw new ParametroInvalidoException(
                    "La fecha de vencimiento no puede ser anterior a la fecha de ingreso.");
        }
        if (!FechaUtils.esFechaValidaNoFutura(request.getFechaIngreso())) {
            throw new ParametroInvalidoException("La fecha de ingreso no puede ser una fecha futura.");
        }

        // 5. Verificar duplicado de número de lote
        if (!lote.getLote().equals(request.getLote()) && loteRepository.findByLote(request.getLote()).isPresent()) {
            throw new DuplicadoException("Ya existe un lote con el número: " + request.getLote());
        }

        // 6. Actualizar datos. La cantidad se sincroniza vía LoteStockService
        // para mantener coherente el desglose por ubicación (RF36).
        int cantidadAnterior = lote.getCantidad();
        int cantidadSolicitada = request.getCantidad() != null
                ? request.getCantidad() : cantidadAnterior;
        loteMapper.updateEntity(lote, request);
        lote.setCantidad(cantidadAnterior);
        lote.setProducto(producto);
        lote.setProveedor(proveedor);

        Lote updated = loteRepository.save(lote);
        int delta = cantidadSolicitada - cantidadAnterior;
        if (delta > 0) {
            loteStockService.ingresar(updated.getId(), null, delta, "Actualización de lote");
        } else if (delta < 0) {
            loteStockService.retirarDesdeDisponibles(updated.getId(), -delta, "Actualización de lote");
        }
        log.info("Lote actualizado: {}", updated.getLote());

        // 7. REGISTRAR EVENTO DE AUDITORÍA (RF34)
        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.LOTE_ACTUALIZADO, "INVENTARIO",
                "Lote actualizado: " + updated.getLote() + " - " + producto.getNombre(),
                null,
                "lote=" + updated.getLote() + ", cantidad=" + updated.getCantidad(),
                "LOTE:" + updated.getId());

        return loteMapper.toResponse(updated);
    }

    @Override
    public LoteResponse obtenerLotePorId(Integer id) {
        Lote lote = loteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lote con ID " + id + " no encontrado."));
        return loteMapper.toResponse(lote);
    }

    @Override
    public List<LoteResponse> listarTodos() {
        return loteRepository.findAll().stream().map(loteMapper::toResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void eliminarLote(Integer id) {
        // 1. Obtener el lote
        Lote lote = loteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lote con ID " + id + " no encontrado."));

        String nombreProducto = lote.getProducto().getNombre();
        String numeroLote = lote.getLote();
        Integer cantidad = lote.getCantidad();

        // 2. Intentar eliminar, capturando excepción de integridad referencial
        try {
            loteRepository.deleteById(id);
            log.info("Lote eliminado: {} (ID: {})", numeroLote, id);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new com.example.proyecto.app.exception.BusinessException("No se puede eliminar el lote '" + numeroLote
                    + "' porque tiene movimientos de stock o ventas asociadas.");
        }

        // 3. REGISTRAR EVENTO DE AUDITORÍA (RF34)
        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.LOTE_ELIMINADO, "INVENTARIO",
                "Lote eliminado: " + numeroLote + " - " + nombreProducto,
                "lote=" + numeroLote + ", cantidad=" + cantidad,
                null,
                "LOTE:" + id);
    }

    // ==============================
    // CONSULTAS ESPECÍFICAS
    // ==============================

    @Override
    public List<LoteResponse> listarPorProducto(Integer productoId) {
        if (!productoRepository.existsById(productoId)) {
            throw new ResourceNotFoundException("Producto con ID " + productoId + " no encontrado.");
        }
        return loteRepository.findByProductoIdOrderByFechaIngresoDesc(productoId).stream().map(loteMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<LoteResponse> listarPorEstado(Lote.EstadoLote estado) {
        return loteRepository.findByEstado(estado).stream().map(loteMapper::toResponse).collect(Collectors.toList());
    }

    @Override
    public LoteResponse buscarPorLote(String numeroLote) {
        Lote lote = loteRepository.findByLote(numeroLote)
                .orElseThrow(() -> new ResourceNotFoundException("Lote con número " + numeroLote + " no encontrado."));
        return loteMapper.toResponse(lote);
    }

    @Override
    public List<LoteResponse> buscarPorLoteContaining(String numeroLote) {
        return loteRepository.findByLoteContaining(numeroLote).stream().map(loteMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<LoteResponse> obtenerLotesProximosAVencer(int diasAnticipacion) {
        LocalDate hoy = LocalDate.now();
        LocalDate fechaLimite = hoy.plusDays(diasAnticipacion);
        return loteRepository.findByFechaVencimientoBetweenAndEstado(hoy, fechaLimite, Lote.EstadoLote.activo).stream()
                .map(loteMapper::toResponse).collect(Collectors.toList());
    }

    @Override
    public List<LoteResponse> obtenerLotesVencidos() {
        LocalDate hoy = LocalDate.now();
        List<Lote> vencidos = loteRepository.findByFechaVencimientoBeforeAndEstadoNot(hoy, Lote.EstadoLote.vencido);
        return vencidos.stream().map(loteMapper::toResponse).collect(Collectors.toList());
    }

    // ==============================
    // OPERACIONES DE ACTUALIZACIÓN DE ESTADO
    // ==============================

    @Override
    @Transactional
    public void marcarComoDeteriorado(Integer id) {
        Lote lote = loteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lote con ID " + id + " no encontrado."));

        String nombreProducto = lote.getProducto().getNombre();
        String numeroLote = lote.getLote();
        Integer cantidad = lote.getCantidad();

        lote.setEstado(Lote.EstadoLote.deteriorado);
        loteRepository.save(lote);
        log.info("Lote {} marcado como deteriorado", id);

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.LOTE_DETERIORADO, "INVENTARIO",
                "Lote marcado como deteriorado: " + numeroLote + " - " + nombreProducto,
                "estado=activo",
                "estado=deteriorado, cantidad=" + cantidad,
                "LOTE:" + id);
    }

    @Override
    @Transactional
    public int actualizarLotesVencidos() {
        int actualizados = loteRepository.marcarLotesVencidos(LocalDate.now(), Lote.EstadoLote.vencido);

        if (actualizados > 0) {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.LOTE_VENCIDO, "INVENTARIO",
                    "Actualización automática de lotes vencidos",
                    null,
                    "lotesMarcadosVencidos=" + actualizados,
                    null);
        }

        return actualizados;
    }

    // ==============================
    // AJUSTE MANUAL DE STOCK
    // ==============================

    @Override
    @Transactional
    public void ajustarStock(Integer loteId, Integer cantidad, Integer usuarioId, String tipoMovimiento,
            String observacion) {
        ajustarStock(loteId, cantidad, usuarioId, tipoMovimiento, observacion, null);
    }

    @Override
    @Transactional
    public void ajustarStock(Integer loteId, Integer cantidad, Integer usuarioId, String tipoMovimiento,
            String observacion, Integer ubicacionId) {
        if (cantidad == 0) {
            throw new ParametroInvalidoException("La cantidad de ajuste no puede ser cero.");
        }

        if (observacion == null || observacion.trim().isEmpty()) {
            throw new ParametroInvalidoException("Debe proporcionar una observación para el ajuste de stock.");
        }

        boolean esMerma = "merma".equalsIgnoreCase(tipoMovimiento);
        if (esMerma && cantidad > 0) {
            throw new ParametroInvalidoException("Las mermas solo pueden reducir el stock (cantidad negativa).");
        }

        Lote lote = loteRepository.findById(loteId)
                .orElseThrow(() -> new ResourceNotFoundException("Lote con ID " + loteId + " no encontrado."));

        int cantidadAnterior = lote.getCantidad();
        String nombreProducto = lote.getProducto().getNombre();
        String numeroLote = lote.getLote();

        // RF36: la cantidad del lote y su desglose por ubicación se actualizan
        // en un único punto (LoteStockService).
        if (cantidad > 0) {
            loteStockService.ingresar(loteId, ubicacionId, cantidad, observacion);
        } else {
            Integer ubicacionRetiro = ubicacionId;
            if (ubicacionRetiro == null) {
                var distribucion = loteStockService.obtenerDistribucion(loteId);
                if (distribucion.isEmpty()) {
                    loteStockService.asegurarSaldoInicial(loteId);
                    distribucion = loteStockService.obtenerDistribucion(loteId);
                }
                if (distribucion.size() > 1) {
                    throw new ParametroInvalidoException(
                            "El lote está repartido en varias ubicaciones. Indique la ubicación "
                            + "desde la que se retira el stock.");
                }
                if (!distribucion.isEmpty()) {
                    ubicacionRetiro = distribucion.get(0).getUbicacionId();
                }
            }
            if (ubicacionRetiro != null) {
                loteStockService.retirar(loteId, ubicacionRetiro, -cantidad, observacion);
            } else {
                loteStockService.retirarDesdeDisponibles(loteId, -cantidad, observacion);
            }
        }

        int nuevaCantidad = cantidadAnterior + cantidad;

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario con ID " + usuarioId + " no encontrado."));

        com.example.proyecto.app.entity.MovimientoStock.TipoMovimiento tipo = esMerma
                ? com.example.proyecto.app.entity.MovimientoStock.TipoMovimiento.merma
                : com.example.proyecto.app.entity.MovimientoStock.TipoMovimiento.ajuste;

        com.example.proyecto.app.entity.MovimientoStock movimiento = com.example.proyecto.app.entity.MovimientoStock
                .builder().lote(lote).usuario(usuario).tipoMovimiento(tipo).cantidad(Math.abs(cantidad))
                .costoUnitario(lote.getPrecioCompra())
                .observacion(
                        observacion + " (Stock anterior: " + cantidadAnterior + ", Stock nuevo: " + nuevaCantidad + ")")
                .build();

        movimientoStockRepository.save(movimiento);

        log.info("Ajuste de stock realizado en lote ID: {}. Tipo: {}, Cantidad ajustada: {}, Nueva cantidad: {}",
                loteId, tipoMovimiento, cantidad, nuevaCantidad);

        try {
            auditoriaRegistroService.registrar(
                    esMerma ? AuditoriaEvento.Accion.MERMA_STOCK : AuditoriaEvento.Accion.AJUSTE_STOCK,
                    "INVENTARIO",
                    "Ajuste de stock: " + nombreProducto + " (Lote " + numeroLote + ") - " + observacion,
                    "stock=" + cantidadAnterior,
                    "stock=" + nuevaCantidad,
                    "LOTE:" + loteId);
        } catch (Exception e) {
            log.error("Error al registrar auditoría de ajuste de stock: {}", e.getMessage());
        }
    }
}