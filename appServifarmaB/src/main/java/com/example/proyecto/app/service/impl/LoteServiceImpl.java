package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.LoteRequest;
import com.example.proyecto.app.dto.response.LoteResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Lote;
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
import com.example.proyecto.app.util.FechaUtils;
import com.example.proyecto.app.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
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

    // Constante para los meses de bloqueo
    private static final long MESES_MINIMOS_VENCIMIENTO = 6;

    // ==============================
    // OPERACIONES CRUD BÁSICAS
    // ==============================

    @Override
    @Transactional
    public LoteResponse crearLote(LoteRequest request) {
        // 1. Validar que el producto exista
        Producto producto = productoRepository.findById(request.getProductoId()).orElseThrow(
                () -> new ResourceNotFoundException("Producto con ID " + request.getProductoId() + " no encontrado."));

        // 2. Validar que el proveedor exista
        Proveedor proveedor = proveedorRepository.findById(request.getProveedorId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Proveedor con ID " + request.getProveedorId() + " no encontrado."));

        // 3. Validar que el usuario exista
        Usuario usuario = usuarioRepository.findById(request.getUsuarioId()).orElseThrow(
                () -> new ResourceNotFoundException("Usuario con ID " + request.getUsuarioId() + " no encontrado."));

        // 4. Validar fechas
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

        // 5. VALIDACIÓN RF31: Factura Duplicada
        if (request.getNumeroFactura() != null && !request.getNumeroFactura().trim().isEmpty()) {
            boolean facturaExiste = loteRepository.existsByProveedorIdAndNumeroFactura(
                    request.getProveedorId(), request.getNumeroFactura());
            if (facturaExiste) {
                throw new DuplicadoException("La factura N° " + request.getNumeroFactura() + 
                        " ya fue registrada para el proveedor " + proveedor.getRazonSocial());
            }
        } else {
            // Si no mandan factura, la seteamos en null para evitar strings vacíos en BD
            request.setNumeroFactura(null);
        }

        // 6. VALIDACIÓN RF31: Bloqueo de lotes con vencimiento menor a 6 meses
        long mesesHastaVencimiento = ChronoUnit.MONTHS.between(LocalDate.now(), request.getFechaVencimiento());
        if (mesesHastaVencimiento < MESES_MINIMOS_VENCIMIENTO) {
            boolean autorizado = Boolean.TRUE.equals(request.getAutorizarVencimientoCorto());
            
            // Si el request no trae autorización, verificamos si el usuario logueado es ADMIN
            if (!autorizado) {
                autorizado = securityUtils.hasRole("admin");
            }

            if (!autorizado) {
                throw new BusinessException("El lote vence en menos de 6 meses (" + mesesHastaVencimiento + 
                        " meses). Se requiere autorización de un Administrador para registrarlo.");
            }
            log.warn("Lote con vencimiento corto registrado bajo autorización. Lote: {}, Meses: {}", 
                    request.getLote(), mesesHastaVencimiento);
        }

        // 7. Verificar duplicado de número de lote (Tu validación original)
        if (loteRepository.findByLote(request.getLote()).isPresent()) {
            throw new DuplicadoException("Ya existe un lote con el número: " + request.getLote());
        }

        // 8. Mapear y guardar lote
        Lote lote = loteMapper.toEntity(request);
        lote.setProducto(producto);
        lote.setProveedor(proveedor);
        Lote saved = loteRepository.save(lote);
        log.info("Lote creado: {} para producto: {}", saved.getLote(), producto.getNombre());

        // 9. CREAR MOVIMIENTO DE STOCK (COMPRA)
        com.example.proyecto.app.entity.MovimientoStock movimiento = com.example.proyecto.app.entity.MovimientoStock
                .builder().lote(saved).usuario(usuario)
                .tipoMovimiento(com.example.proyecto.app.entity.MovimientoStock.TipoMovimiento.compra)
                .cantidad(saved.getCantidad()).costoUnitario(saved.getPrecioCompra())
                .observacion("Ingreso inicial de lote. Factura: " + (saved.getNumeroFactura() != null ? saved.getNumeroFactura() : "N/A"))
                .build();

        movimientoStockRepository.save(movimiento);
        log.info("Movimiento de compra registrado para el lote ID: {}", saved.getId());

        // 10. REGISTRAR EVENTO DE AUDITORÍA (RF34)
        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.LOTE_CREADO, "INVENTARIO",
                "Lote creado: " + saved.getLote() + " - " + producto.getNombre(),
                null,
                "lote=" + saved.getLote() + ", cantidad=" + saved.getCantidad()
                        + ", proveedor=" + proveedor.getRazonSocial(),
                "LOTE:" + saved.getId());

        return loteMapper.toResponse(saved);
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
        if (!lote.getProveedor().getId().equals(request.getProveedorId())) {
            proveedor = proveedorRepository.findById(request.getProveedorId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Proveedor con ID " + request.getProveedorId() + " no encontrado."));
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

        // 6. Actualizar datos
        loteMapper.updateEntity(lote, request);
        lote.setProducto(producto);
        lote.setProveedor(proveedor);

        Lote updated = loteRepository.save(lote);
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
        if (cantidad == 0) {
            throw new ParametroInvalidoException("La cantidad de ajuste no puede ser cero.");
        }

        if (observacion == null || observacion.trim().isEmpty()) {
            throw new ParametroInvalidoException("Debe proporcionar una observación para el ajuste de stock.");
        }

        Lote lote = loteRepository.findById(loteId)
                .orElseThrow(() -> new ResourceNotFoundException("Lote con ID " + loteId + " no encontrado."));

        int nuevaCantidad = lote.getCantidad() + cantidad;

        if (nuevaCantidad < 0) {
            throw new ParametroInvalidoException("El ajuste resultaría en stock negativo. Stock actual: "
                    + lote.getCantidad() + ", ajuste: " + cantidad);
        }

        int cantidadAnterior = lote.getCantidad();
        String nombreProducto = lote.getProducto().getNombre();
        String numeroLote = lote.getLote();

        lote.setCantidad(nuevaCantidad);
        loteRepository.save(lote);

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario con ID " + usuarioId + " no encontrado."));

        com.example.proyecto.app.entity.MovimientoStock.TipoMovimiento tipo;
        boolean esMerma = "merma".equalsIgnoreCase(tipoMovimiento);

        if (esMerma) {
            tipo = com.example.proyecto.app.entity.MovimientoStock.TipoMovimiento.merma;
            if (cantidad > 0) {
                throw new ParametroInvalidoException("Las mermas solo pueden reducir el stock (cantidad negativa).");
            }
        } else {
            tipo = com.example.proyecto.app.entity.MovimientoStock.TipoMovimiento.ajuste;
        }

        com.example.proyecto.app.entity.MovimientoStock movimiento = com.example.proyecto.app.entity.MovimientoStock
                .builder().lote(lote).usuario(usuario).tipoMovimiento(tipo).cantidad(Math.abs(cantidad))
                .costoUnitario(lote.getPrecioCompra())
                .observacion(
                        observacion + " (Stock anterior: " + cantidadAnterior + ", Stock nuevo: " + nuevaCantidad + ")")
                .build();

        movimientoStockRepository.save(movimiento);

        log.info("Ajuste de stock realizado en lote ID: {}. Tipo: {}, Cantidad ajustada: {}, Nueva cantidad: {}",
                loteId, tipoMovimiento, cantidad, nuevaCantidad);

        if (nuevaCantidad == 0 && lote.getEstado() == Lote.EstadoLote.activo) {
            lote.setEstado(Lote.EstadoLote.agotado);
            loteRepository.save(lote);
            log.info("Lote ID: {} actualizado a estado 'agotado' tras ajuste", loteId);
        }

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