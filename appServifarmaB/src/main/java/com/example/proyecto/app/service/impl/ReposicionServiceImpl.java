package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.EditarSugerenciaRequest;
import com.example.proyecto.app.dto.request.ItemReposicionRequest;
import com.example.proyecto.app.dto.response.ConversionReposicionResponse;
import com.example.proyecto.app.dto.response.GeneracionReposicionResponse;
import com.example.proyecto.app.dto.response.OrdenCompraResponse;
import com.example.proyecto.app.dto.response.ReposicionPaginaResponse;
import com.example.proyecto.app.dto.response.ReposicionResumenResponse;
import com.example.proyecto.app.dto.response.ReposicionSugeridaResponse;
import com.example.proyecto.app.dto.response.ReposicionSugeridaResponse.ProveedorOpcion;
import com.example.proyecto.app.entity.*;
import com.example.proyecto.app.entity.OrdenCompra.EstadoOrden;
import com.example.proyecto.app.entity.SugerenciaReposicion.EstadoSugerencia;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.repository.*;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.ConfiguracionService;
import com.example.proyecto.app.service.OrdenCompraService;
import com.example.proyecto.app.service.ReposicionService;
import com.example.proyecto.app.util.SecurityUtils;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReposicionServiceImpl implements ReposicionService {

    private static final String ZONA = "America/Lima";
    private static final String CLAVE_HORA = "hora_generacion_reposicion";
    private static final LocalTime HORA_DEFECTO = LocalTime.of(6, 0);
    private static final BigDecimal FACTOR_SIN_HISTORIAL = new BigDecimal("0.6");

    private final ProductoRepository productoRepository;
    private final LoteRepository loteRepository;
    private final DemandaInsatisfechaRepository demandaRepository;
    private final ProveedorRepository proveedorRepository;
    private final ParametroSistemaRepository parametroRepository;
    private final DetalleOrdenCompraRepository detalleOrdenRepository;
    private final SugerenciaReposicionRepository sugerenciaRepository;
    private final ObjectProvider<OrdenCompraService> ordenCompraService;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final ConfiguracionService configuracionService;
    private final SecurityUtils securityUtils;

    @Override
    @Transactional
    public GeneracionReposicionResponse generarAhora() {
        GeneracionReposicionResponse resultado = generar();
        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.GENERACION_REPOSICION,
                "REPOSICION",
                "Generación manual de reposición sugerida del " + resultado.getFecha(),
                null,
                "creadas=" + resultado.getCreadas() + ", actualizadas=" + resultado.getActualizadas(),
                String.valueOf(resultado.getFecha()));
        return resultado;
    }

    @Override
    @Transactional
    public void ejecutarGeneracionDiaria() {
        if (!esHoraProgramada()) {
            log.debug("Generación diaria omitida: la hora configurada es {}", horaProgramada());
            return;
        }
        GeneracionReposicionResponse resultado = generar();
        if (resultado.getCreadas() > 0 || resultado.getActualizadas() > 0) {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.GENERACION_REPOSICION,
                    "REPOSICION",
                    "Generación programada de reposición sugerida del " + resultado.getFecha(),
                    null,
                    "creadas=" + resultado.getCreadas() + ", actualizadas=" + resultado.getActualizadas(),
                    String.valueOf(resultado.getFecha()));
        }
    }

    @Override
    @Transactional
    public void ejecutarGeneracionAlArrancar() {
        GeneracionReposicionResponse resultado = generar();
        if (resultado.getCreadas() > 0 || resultado.getActualizadas() > 0) {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.GENERACION_REPOSICION,
                    "REPOSICION",
                    "Generación al arrancar de reposición sugerida del " + resultado.getFecha(),
                    null,
                    "creadas=" + resultado.getCreadas() + ", actualizadas=" + resultado.getActualizadas(),
                    String.valueOf(resultado.getFecha()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ReposicionPaginaResponse listar(String estado, Integer proveedorId, String busqueda,
                                           int pagina, int tamano) {
        EstadoSugerencia estadoFiltro = parseEstado(estado);
        String texto = busqueda == null || busqueda.isBlank() ? null : busqueda.trim().toLowerCase(Locale.ROOT);
        Specification<SugerenciaReposicion> filtro = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (estadoFiltro != null) {
                predicates.add(cb.equal(root.get("estado"), estadoFiltro));
            }
            if (proveedorId != null) {
                predicates.add(cb.equal(root.get("proveedor").get("id"), proveedorId));
            }
            if (texto != null) {
                String patron = "%" + texto + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("producto").get("nombre")), patron),
                        cb.like(cb.lower(root.get("producto").get("codigoBarras")), patron)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        int paginaSegura = Math.max(pagina, 0);
        int tamanoSeguro = tamano <= 0 ? 20 : Math.min(tamano, 100);
        Page<SugerenciaReposicion> resultado = sugerenciaRepository.findAll(filtro,
                PageRequest.of(paginaSegura, tamanoSeguro,
                        Sort.by(Sort.Direction.DESC, "fecha")
                                .and(Sort.by(Sort.Direction.ASC, "producto.nombre"))
                                .and(Sort.by(Sort.Direction.ASC, "id"))));

        List<Proveedor> proveedores = proveedorRepository.findAllByOrderByRazonSocialAsc();
        Map<Integer, List<Lote>> lotesPorProducto = new HashMap<>();
        for (SugerenciaReposicion sugerencia : resultado.getContent()) {
            Integer productoId = sugerencia.getProducto().getId();
            lotesPorProducto.putIfAbsent(productoId, loteRepository.findByProductoId(productoId));
        }

        List<ReposicionSugeridaResponse> contenido = resultado.getContent().stream()
                .map(s -> toResponse(s, proveedores, lotesPorProducto))
                .toList();

        return ReposicionPaginaResponse.builder()
                .contenido(contenido)
                .totalRegistros(resultado.getTotalElements())
                .pagina(resultado.getNumber())
                .tamano(resultado.getSize())
                .totalPaginas(resultado.getTotalPages())
                .pendientes(sugerenciaRepository.countByEstado(EstadoSugerencia.PENDIENTE))
                .aprobadas(sugerenciaRepository.countByEstado(EstadoSugerencia.APROBADA))
                .convertidas(sugerenciaRepository.countByEstado(EstadoSugerencia.CONVERTIDA))
                .proveedores(proveedores.stream()
                        .map(p -> new ProveedorOpcion(p.getId(), p.getRazonSocial(), null, false))
                        .toList())
                .build();
    }

    @Override
    @Transactional
    public void editar(Integer id, EditarSugerenciaRequest request) {
        SugerenciaReposicion sugerencia = buscar(id);
        if (sugerencia.getEstado() != EstadoSugerencia.PENDIENTE) {
            throw new BusinessException("Solo se pueden editar sugerencias pendientes.");
        }
        if (request == null || (request.getCantidad() == null && request.getProveedorId() == null)) {
            throw new BusinessException("Indica la cantidad o el proveedor a editar.");
        }

        String anterior = "cantidad=" + sugerencia.getCantidadEditada()
                + ", proveedor=" + nombreProveedor(sugerencia.getProveedor());

        if (request.getCantidad() != null) {
            if (request.getCantidad() < 0) {
                throw new BusinessException("La cantidad no puede ser negativa.");
            }
            sugerencia.setCantidadEditada(request.getCantidad());
        }
        if (request.getProveedorId() != null) {
            Proveedor proveedor = proveedorRepository.findById(request.getProveedorId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Proveedor no encontrado: " + request.getProveedorId()));
            sugerencia.setProveedor(proveedor);
            sugerencia.setPrecioEstimado(precioEstimado(sugerencia.getProducto(), proveedor));
        }

        sugerencia.setUsuarioEdicion(securityUtils.getUsuarioAutenticado());
        sugerencia.setFechaEdicion(LocalDateTime.now());
        sugerenciaRepository.save(sugerencia);

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.EDICION_REPOSICION,
                "REPOSICION",
                "Edición de sugerencia de reposición de " + sugerencia.getProducto().getNombre(),
                anterior,
                "cantidad=" + sugerencia.getCantidadEditada()
                        + ", proveedor=" + nombreProveedor(sugerencia.getProveedor()),
                String.valueOf(id));
    }

    @Override
    @Transactional
    public void aprobar(List<Integer> ids) {
        List<SugerenciaReposicion> sugerencias = buscarTodos(ids).stream()
                .filter(s -> s.getEstado() == EstadoSugerencia.PENDIENTE)
                .toList();
        if (sugerencias.isEmpty()) {
            log.debug("No hay sugerencias pendientes que aprobar");
            return;
        }
        Usuario usuario = securityUtils.getUsuarioAutenticado();
        LocalDateTime ahora = LocalDateTime.now();
        for (SugerenciaReposicion sugerencia : sugerencias) {
            sugerencia.setEstado(EstadoSugerencia.APROBADA);
            sugerencia.setUsuarioAprobacion(usuario);
            sugerencia.setFechaAprobacion(ahora);
        }
        sugerenciaRepository.saveAll(sugerencias);

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.APROBACION_REPOSICION,
                "REPOSICION",
                "Aprobación de " + sugerencias.size() + " sugerencia(s) de reposición",
                null,
                sugerencias.stream().map(s -> String.valueOf(s.getId())).toList().toString(),
                ids.toString());
    }

    @Override
    @Transactional
    public void descartar(List<Integer> ids) {
        List<SugerenciaReposicion> sugerencias = buscarTodos(ids).stream()
                .filter(s -> s.getEstado() == EstadoSugerencia.PENDIENTE)
                .toList();
        if (sugerencias.isEmpty()) {
            throw new BusinessException("No hay sugerencias pendientes para descartar.");
        }
        for (SugerenciaReposicion sugerencia : sugerencias) {
            sugerencia.setEstado(EstadoSugerencia.DESCARTADA);
        }
        sugerenciaRepository.saveAll(sugerencias);
    }

    @Override
    @Transactional
    public ConversionReposicionResponse convertir(List<Integer> ids) {
        List<SugerenciaReposicion> sugerencias = buscarTodos(ids);
        List<SugerenciaReposicion> aprobadas = sugerencias.stream()
                .filter(s -> s.getEstado() == EstadoSugerencia.APROBADA)
                .toList();
        if (aprobadas.isEmpty()) {
            throw new BusinessException("Selecciona sugerencias aprobadas que aún no se hayan convertido.");
        }
        List<SugerenciaReposicion> incompletas = aprobadas.stream()
                .filter(s -> s.getProveedor() == null
                        || s.getCantidadEditada() == null
                        || s.getCantidadEditada() <= 0)
                .toList();
        if (!incompletas.isEmpty()) {
            throw new BusinessException(
                    "Todas las sugerencias aprobadas deben tener proveedor y cantidad mayor a cero antes de convertir.");
        }

        List<ItemReposicionRequest> items = aprobadas.stream()
                .map(s -> {
                    ItemReposicionRequest item = new ItemReposicionRequest();
                    item.setProductoId(s.getProducto().getId());
                    item.setProveedorId(s.getProveedor().getId());
                    item.setCantidad(s.getCantidadEditada());
                    return item;
                })
                .toList();

        List<OrdenCompraResponse> ordenes = ordenCompraService.getObject().crearDesdeReposicion(items);
        LocalDateTime ahora = LocalDateTime.now();
        for (SugerenciaReposicion sugerencia : aprobadas) {
            sugerencia.setEstado(EstadoSugerencia.CONVERTIDA);
            sugerencia.setFechaAprobacion(sugerencia.getFechaAprobacion() == null ? ahora : sugerencia.getFechaAprobacion());
        }
        sugerenciaRepository.saveAll(aprobadas);

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.CONVERSION_REPOSICION,
                "REPOSICION",
                "Conversión de " + aprobadas.size() + " sugerencia(s) en "
                        + ordenes.size() + " orden(es) de compra",
                null,
                ordenes.stream().map(o -> String.valueOf(o.getId())).toList().toString(),
                ids.toString());

        return ConversionReposicionResponse.builder()
                .ordenes(ordenes)
                .sugerenciasConvertidas(aprobadas.size())
                .mensaje("Se crearon " + ordenes.size() + " orden(es) de compra en borrador.")
                .build();
    }

    @Override
    @Transactional
    public ConversionReposicionResponse aprobarYGenerar(List<Integer> ids) {
        aprobar(ids);
        return convertir(ids);
    }

    @Override
    @Transactional(readOnly = true)
    public ReposicionResumenResponse obtenerResumen() {
        LocalDateTime ultima = sugerenciaRepository.findUltimaFecha()
                .map(fecha -> fecha.atStartOfDay())
                .orElse(null);
        return new ReposicionResumenResponse(
                ultima,
                sugerenciaRepository.countByEstado(EstadoSugerencia.PENDIENTE),
                sugerenciaRepository.countByEstado(EstadoSugerencia.APROBADA),
                sugerenciaRepository.countByEstado(EstadoSugerencia.CONVERTIDA));
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal precioEstimado(Producto producto, Proveedor proveedor) {
        List<Lote> lotes = loteRepository.findByProductoId(producto.getId());
        Lote delProveedor = proveedor == null ? null : ultimoLote(lotes, proveedor.getId());
        if (delProveedor != null && delProveedor.getPrecioCompra() != null) {
            return delProveedor.getPrecioCompra();
        }
        return precioReferencia(producto, ultimoLote(lotes, null));
    }

    private GeneracionReposicionResponse generar() {
        LocalDate hoy = LocalDate.now(ZoneId.of(ZONA));
        int periodoDias = Math.max(1, (int) parametro("dias_periodo_demanda_reposicion", 90));
        int diasEntrega = Math.max(0, (int) parametro("dias_entrega_proveedor", 7));
        int diasMargen = Math.max(0, (int) parametro("margen_seguridad_reposicion", 7));
        LocalDateTime desde = hoy.minusDays(periodoDias).atStartOfDay();

        Map<Integer, Long> ventas = mapaNumeros(productoRepository.sumVentasAgrupadasDesde(desde));
        Map<Integer, Long> stock = mapaNumeros(loteRepository.sumStockAgrupado(Lote.EstadoLote.activo));
        Map<String, Long> demanda = mapaTexto(demandaRepository.contarDemandaAgrupadaDesde(desde));
        Map<Integer, Long> pedidos = mapaNumeros(detalleOrdenRepository
                .sumPedidosAbiertosAgrupados(List.of(EstadoOrden.borrador, EstadoOrden.enviada)));

        Map<Integer, SugerenciaReposicion> existentes = new HashMap<>();
        for (SugerenciaReposicion sugerencia : sugerenciaRepository.findByFecha(hoy)) {
            existentes.put(sugerencia.getProducto().getId(), sugerencia);
        }

        int creadas = 0;
        int actualizadas = 0;
        int omitidas = 0;

        for (Producto producto : productoRepository.findAll()) {
            int stockActual = stock.getOrDefault(producto.getId(), 0L).intValue();
            int stockMinimo = producto.getStockMinimo() == null ? 0 : producto.getStockMinimo();
            if (stockActual > stockMinimo) continue;

            SugerenciaReposicion anterior = existentes.get(producto.getId());
            if (anterior != null && anterior.getEstado() != EstadoSugerencia.PENDIENTE) {
                omitidas++;
                continue;
            }

            long ventasPeriodo = ventas.getOrDefault(producto.getId(), 0L);
            long demandaInsatisfecha = demandaInsatisfecha(demanda, producto.getNombre());
            int unidadesPedidas = pedidos.getOrDefault(producto.getId(), 0L).intValue();
            double demandaDiaria = ventasPeriodo / (double) periodoDias;
            double promedioRedondeado = Math.round(demandaDiaria * 100.0) / 100.0;
            double requerimiento = demandaDiaria * (diasEntrega + diasMargen)
                    + demandaInsatisfecha - stockActual - unidadesPedidas;
            int cantidadSugerida = (int) Math.ceil(Math.max(requerimiento, 0));

            List<Lote> lotes = loteRepository.findByProductoId(producto.getId());
            Lote ultimo = ultimoLote(lotes, null);
            Proveedor proveedorSugerido = ultimo == null ? null : ultimo.getProveedor();
            BigDecimal precio = precioEstimado(producto, proveedorSugerido);

            boolean cambio;
            SugerenciaReposicion sugerencia;
            if (anterior == null) {
                sugerencia = new SugerenciaReposicion();
                sugerencia.setProducto(producto);
                sugerencia.setFecha(hoy);
                sugerencia.setEstado(EstadoSugerencia.PENDIENTE);
                sugerencia.setCantidadEditada(cantidadSugerida);
                sugerencia.setProveedor(proveedorSugerido);
                cambio = true;
                creadas++;
            } else {
                sugerencia = anterior;
                cambio = !Objects.equals(anterior.getCantidadSugerida(), cantidadSugerida)
                        || !Objects.equals(anterior.getStockActual(), stockActual)
                        || !Objects.equals(anterior.getStockMinimo(), stockMinimo)
                        || !Objects.equals(anterior.getVentas90Dias(), ventasPeriodo)
                        || !Objects.equals(anterior.getPromedioDiario(), promedioRedondeado)
                        || !Objects.equals(idProveedor(anterior.getProveedorSugerido()),
                                idProveedor(proveedorSugerido))
                        || !Objects.equals(anterior.getPrecioEstimado(), precio);
                if (anterior.getUsuarioEdicion() == null) {
                    sugerencia.setCantidadEditada(cantidadSugerida);
                    sugerencia.setProveedor(proveedorSugerido);
                }
                if (cambio) actualizadas++;
            }

            sugerencia.setCantidadSugerida(cantidadSugerida);
            sugerencia.setProveedorSugerido(proveedorSugerido);
            sugerencia.setStockActual(stockActual);
            sugerencia.setStockMinimo(stockMinimo);
            sugerencia.setVentas90Dias(ventasPeriodo);
            sugerencia.setPromedioDiario(promedioRedondeado);
            sugerencia.setPrecioEstimado(precio);
            sugerenciaRepository.save(sugerencia);
        }

        log.info("Reposición del {}: {} creadas, {} actualizadas, {} sin cambios",
                hoy, creadas, actualizadas, omitidas);
        return GeneracionReposicionResponse.builder()
                .fecha(hoy)
                .creadas(creadas)
                .actualizadas(actualizadas)
                .omitidas(omitidas)
                .totalPendientes(sugerenciaRepository.countByEstado(EstadoSugerencia.PENDIENTE))
                .build();
    }

    private ReposicionSugeridaResponse toResponse(SugerenciaReposicion sugerencia,
                                                   List<Proveedor> proveedores,
                                                   Map<Integer, List<Lote>> lotesPorProducto) {
        Producto producto = sugerencia.getProducto();
        List<Lote> lotes = lotesPorProducto.getOrDefault(producto.getId(), List.of());

        ReposicionSugeridaResponse dto = new ReposicionSugeridaResponse();
        dto.setId(sugerencia.getId());
        dto.setProductoId(producto.getId());
        dto.setNombreProducto(producto.getNombre());
        dto.setStockActual(sugerencia.getStockActual());
        dto.setStockMinimo(sugerencia.getStockMinimo());
        dto.setVentas90Dias(sugerencia.getVentas90Dias());
        dto.setPromedioDiario(sugerencia.getPromedioDiario());
        dto.setCantidadSugerida(sugerencia.getCantidadSugerida());
        dto.setCantidadEditada(sugerencia.getCantidadEditada());
        dto.setEstado(sugerencia.getEstado());
        dto.setFecha(sugerencia.getFecha());
        dto.setFechaEdicion(sugerencia.getFechaEdicion());
        dto.setFechaAprobacion(sugerencia.getFechaAprobacion());
        dto.setUsuarioEdicion(nombreUsuario(sugerencia.getUsuarioEdicion()));
        dto.setUsuarioAprobacion(nombreUsuario(sugerencia.getUsuarioAprobacion()));
        dto.setProveedorSugeridoId(idProveedor(sugerencia.getProveedorSugerido()));
        dto.setProveedorSugerido(nombreProveedor(sugerencia.getProveedorSugerido()));
        dto.setProveedorId(idProveedor(sugerencia.getProveedor()));
        dto.setProveedorNombre(nombreProveedor(sugerencia.getProveedor()));
        dto.setPrecioEstimado(sugerencia.getPrecioEstimado());

        List<ProveedorOpcion> opciones = new ArrayList<>();
        for (Proveedor proveedor : proveedores) {
            Lote delProveedor = ultimoLote(lotes, proveedor.getId());
            opciones.add(new ProveedorOpcion(
                    proveedor.getId(),
                    proveedor.getRazonSocial(),
                    delProveedor != null && delProveedor.getPrecioCompra() != null
                            ? delProveedor.getPrecioCompra()
                            : precioReferencia(producto, ultimoLote(lotes, null)),
                    delProveedor != null));
        }
        dto.setOpciones(opciones);
        return dto;
    }

    private SugerenciaReposicion buscar(Integer id) {
        return sugerenciaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sugerencia de reposición no encontrada: " + id));
    }

    private List<SugerenciaReposicion> buscarTodos(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("No se seleccionaron sugerencias.");
        }
        List<Integer> distintos = ids.stream().filter(Objects::nonNull).distinct().toList();
        List<SugerenciaReposicion> sugerencias = sugerenciaRepository.findAllById(distintos).stream()
                .sorted(Comparator.comparing(SugerenciaReposicion::getId))
                .toList();
        if (sugerencias.size() != distintos.size()) {
            throw new ResourceNotFoundException("Una o más sugerencias seleccionadas no existen.");
        }
        return sugerencias;
    }

    private EstadoSugerencia parseEstado(String estado) {
        if (estado == null || estado.isBlank()) return null;
        try {
            return EstadoSugerencia.valueOf(estado.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Estado de sugerencia no válido: " + estado);
        }
    }

    private boolean esHoraProgramada() {
        LocalTime ahora = LocalTime.now(ZoneId.of(ZONA)).truncatedTo(ChronoUnit.MINUTES);
        return ahora.equals(horaProgramada().truncatedTo(ChronoUnit.MINUTES));
    }

    private LocalTime horaProgramada() {
        String valor = configuracionService.getValor(CLAVE_HORA);
        if (valor == null || valor.isBlank()) {
            valor = parametroRepository.findValorByClave(CLAVE_HORA).orElse("06:00");
        }
        try {
            return LocalTime.parse(valor.trim().replace('.', ':'));
        } catch (DateTimeParseException e) {
            log.warn("Hora de generación de reposición no válida ({}). Se usa 06:00.", valor);
            return HORA_DEFECTO;
        }
    }

    private double parametro(String clave, double porDefecto) {
        return parametroRepository.findValorByClave(clave).map(valor -> {
            try {
                return Double.parseDouble(valor.trim());
            } catch (NumberFormatException e) {
                return porDefecto;
            }
        }).orElse(porDefecto);
    }

    private Lote ultimoLote(List<Lote> lotes, Integer proveedorId) {
        return lotes.stream()
                .filter(l -> proveedorId == null
                        || (l.getProveedor() != null && proveedorId.equals(l.getProveedor().getId())))
                .max(Comparator.comparing(Lote::getId))
                .orElse(null);
    }

    private BigDecimal precioReferencia(Producto producto, Lote ultimo) {
        if (ultimo != null && ultimo.getPrecioCompra() != null) return ultimo.getPrecioCompra();
        BigDecimal precioVenta = producto.getPrecioVentaActual() == null
                ? BigDecimal.ZERO : producto.getPrecioVentaActual();
        return precioVenta.multiply(FACTOR_SIN_HISTORIAL).setScale(2, RoundingMode.HALF_UP);
    }

    private Map<Integer, Long> mapaNumeros(List<Object[]> filas) {
        Map<Integer, Long> resultado = new HashMap<>();
        for (Object[] fila : filas) {
            resultado.put(((Number) fila[0]).intValue(), ((Number) fila[1]).longValue());
        }
        return resultado;
    }

    private Map<String, Long> mapaTexto(List<Object[]> filas) {
        Map<String, Long> resultado = new HashMap<>();
        for (Object[] fila : filas) {
            if (fila[0] == null) continue;
            resultado.merge(fila[0].toString().toLowerCase(Locale.ROOT),
                    ((Number) fila[1]).longValue(), Long::sum);
        }
        return resultado;
    }

    private long demandaInsatisfecha(Map<String, Long> demanda, String nombreProducto) {
        if (nombreProducto == null) return 0L;
        String nombre = nombreProducto.toLowerCase(Locale.ROOT);
        return demanda.entrySet().stream()
                .filter(entry -> entry.getKey().contains(nombre))
                .mapToLong(Map.Entry::getValue)
                .sum();
    }

    private Integer idProveedor(Proveedor proveedor) {
        return proveedor == null ? null : proveedor.getId();
    }

    private String nombreProveedor(Proveedor proveedor) {
        return proveedor == null ? "Sin proveedor" : proveedor.getRazonSocial();
    }

    private String nombreUsuario(Usuario usuario) {
        return usuario == null ? null : usuario.getUsuario();
    }
}
