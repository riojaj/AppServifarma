package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.projection.ItemRotacionProjection;
import com.example.proyecto.app.dto.projection.ProductoMargenProjection;
import com.example.proyecto.app.dto.projection.ResumenRotacionProjection;
import com.example.proyecto.app.dto.projection.ValorPeriodoProjection;
import com.example.proyecto.app.dto.response.EstadisticasVentasResponse;
import com.example.proyecto.app.dto.response.ReporteDigemitResponse;
import com.example.proyecto.app.dto.response.ReporteRentabilidadResponse;
import com.example.proyecto.app.dto.response.ReporteRotacionPermanenciaResponse;
import com.example.proyecto.app.entity.*;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.repository.*;
import com.example.proyecto.app.service.ReporteService;
import com.example.proyecto.app.util.UmbralesRotacionProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;


@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReporteServiceImpl implements ReporteService {

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final LoteRepository loteRepository;
    private final ProductoRepository productoRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final DevolucionRepository devolucionRepository;
    private final UmbralesRotacionProvider umbralesRotacionProvider;


    // ==============================
    // REPORTE DIGEMIT (RF5, RF26)
    // ==============================

    @Override
    public ReporteDigemitResponse generarReporteDigemit(String mes) {
        log.info("Generando reporte DIGEMIT para el mes: {}", mes);

        YearMonth yearMonth = parsearMes(mes);
        int year = yearMonth.getYear();
        int month = yearMonth.getMonthValue();

        // Obtener todas las ventas del mes (para filtrar productos que tuvieron movimiento)
        // O mejor: Obtener todos los productos y sus lotes activos/vencidos para el mes.
        // Según la normativa, DIGEMIT pide el listado de todos los productos con sus lotes y vencimientos.
        List<Producto> productos = productoRepository.findAll();

        List<ReporteDigemitResponse.Item> items = new ArrayList<>();

        for (Producto producto : productos) {
            // Obtener todos los lotes del producto (activos, vencidos, agotados, etc.)
        	List<Lote> lotes = loteRepository.findByProductoId(producto.getId());

            for (Lote lote : lotes) {
                // Solo incluir lotes que existieron/estuvieron activos en el mes (fecha ingreso <= fin de mes)
                LocalDate inicioMes = LocalDate.of(year, month, 1);
                LocalDate finMes = inicioMes.with(TemporalAdjusters.lastDayOfMonth());

                if (lote.getFechaIngreso().isBefore(finMes.plusDays(1))) {
                    items.add(ReporteDigemitResponse.Item.builder()
                            .codigoProducto(producto.getCodigoBarras() != null ? producto.getCodigoBarras() : "N/A")
                            .nombreProducto(producto.getNombre())
                            .laboratorio(producto.getFabricante() != null ? producto.getFabricante().getNombre() : "N/A")
                            .principioActivo(producto.getPrincipioActivo() != null ? producto.getPrincipioActivo() : "N/A")
                            .lote(lote.getLote())
                            .fechaVencimiento(lote.getFechaVencimiento())
                            .cantidad(lote.getCantidad() > 0 ? lote.getCantidad() : 0) // Stock actual del lote
                            .build());
                }
            }
        }

        log.info("Reporte DIGEMIT generado con {} items", items.size());
        return ReporteDigemitResponse.builder()
                .mes(mes)
                .fechaGeneracion(LocalDate.now())
                .items(items)
                .build();
    }

    private YearMonth parsearMes(String mes) {
        if (mes == null || !mes.matches("\\d{4}-\\d{2}")) {
            throw new BusinessException("El mes debe tener el formato YYYY-MM.");
        }
        try {
            return YearMonth.parse(mes);
        } catch (Exception ex) {
            throw new BusinessException("El mes indicado no es válido.");
        }
    }

    // ==============================
    // REPORTE DE RENTABILIDAD REAL (RF11)
    // ==============================

    @Override
    public ReporteRentabilidadResponse generarReporteRentabilidad(LocalDate fechaInicio, LocalDate fechaFin) {
        log.info("Generando reporte de rentabilidad desde {} hasta {}", fechaInicio, fechaFin);

        // 1. Calcular ingresos totales (ventas completadas en el período)
        LocalDateTime inicioDateTime = fechaInicio.atStartOfDay();
        LocalDateTime finDateTime = fechaFin.atTime(23, 59, 59);

        BigDecimal ingresosBrutos = ventaRepository.sumTotalByFechaBetweenAndEstado(
                inicioDateTime, finDateTime, Venta.EstadoVenta.completada);
        BigDecimal devoluciones = devolucionRepository.sumMontoByPeriodo(
                inicioDateTime, finDateTime, Devolucion.Estado.aprobada);
        BigDecimal ingresosTotales = ingresosBrutos.subtract(devoluciones);

        // 2. Calcular costo de ventas (suma de precio_compra_unitario * cantidad en detalle_ventas)
        // y descontar el costo de las unidades devueltas en el período.
        BigDecimal costoBruto = detalleVentaRepository.sumCostoCompraByFechaBetween(inicioDateTime, finDateTime);
        BigDecimal costoDevuelto = devolucionRepository.sumCostoByPeriodo(
                inicioDateTime, finDateTime, Devolucion.Estado.aprobada);
        BigDecimal costoVentas = costoBruto.subtract(costoDevuelto);

        // 3. Calcular mermas (productos caducados o deteriorados en el período)
        BigDecimal mermas = calcularMermas(fechaInicio, fechaFin);

        // 4. Calcular margen bruto y neto
        BigDecimal margenBruto = ingresosTotales.subtract(costoVentas);
        BigDecimal margenNeto = margenBruto.subtract(mermas);

        // 5. Calcular rentabilidad por categoría (opcional)
        List<ReporteRentabilidadResponse.RentabilidadCategoria> categorias = calcularRentabilidadPorCategoria(
                inicioDateTime, finDateTime);

        log.info("Reporte de rentabilidad generado: Ingresos={}, Costo={}, Mermas={}, MargenNeto={}",
                ingresosTotales, costoVentas, mermas, margenNeto);

        return ReporteRentabilidadResponse.builder()
                .fechaInicio(fechaInicio)
                .fechaFin(fechaFin)
                .ingresosTotales(ingresosTotales)
                .costoVentas(costoVentas)
                .mermas(mermas)
                .margenBruto(margenBruto)
                .margenNeto(margenNeto)
                .categorias(categorias)
                .build();
    }

    @Override
    public ReporteRentabilidadResponse generarReporteRentabilidadDetallado(LocalDate fechaInicio, LocalDate fechaFin) {
        validarFechasRentabilidad(fechaInicio, fechaFin);
        ReporteRentabilidadResponse reporte = generarReporteRentabilidad(fechaInicio, fechaFin);
        completarVariaciones(reporte, fechaInicio, fechaFin);
        String granularidad = determinarGranularidad(fechaInicio, fechaFin);
        reporte.setGranularidadSerie(granularidad);
        reporte.setSerieTemporal(construirSerieTemporal(fechaInicio, fechaFin, granularidad));
        LocalDateTime inicioDateTime = fechaInicio.atStartOfDay();
        LocalDateTime finDateTime = fechaFin.atTime(23, 59, 59);
        reporte.setProductosMayorMargen(mapearProductosMargen(
                detalleVentaRepository.findProductosMayorMargen(inicioDateTime, finDateTime, 5)));
        reporte.setProductosMenorMargen(mapearProductosMargen(
                detalleVentaRepository.findProductosMenorMargen(inicioDateTime, finDateTime, 5)));
        return reporte;
    }

    private void validarFechasRentabilidad(LocalDate fechaInicio, LocalDate fechaFin) {
        if (fechaInicio == null || fechaFin == null) {
            throw new BusinessException("Las fechas del reporte son obligatorias");
        }
        if (fechaInicio.isAfter(fechaFin)) {
            throw new BusinessException("La fecha de inicio no puede ser posterior a la fecha de fin");
        }
    }

    private void completarVariaciones(ReporteRentabilidadResponse reporte, LocalDate fechaInicio, LocalDate fechaFin) {
        long diasPeriodo = ChronoUnit.DAYS.between(fechaInicio, fechaFin) + 1;
        LocalDate inicioAnterior = fechaInicio.minusDays(diasPeriodo);
        LocalDate finAnterior = fechaInicio.minusDays(1);
        LocalDateTime inicioAnteriorDateTime = inicioAnterior.atStartOfDay();
        LocalDateTime finAnteriorDateTime = finAnterior.atTime(23, 59, 59);

        BigDecimal ingresosAnterior = ventaRepository.sumTotalByFechaBetweenAndEstado(
                        inicioAnteriorDateTime, finAnteriorDateTime, Venta.EstadoVenta.completada)
                .subtract(devolucionRepository.sumMontoByPeriodo(
                        inicioAnteriorDateTime, finAnteriorDateTime, Devolucion.Estado.aprobada));
        BigDecimal costosAnterior = detalleVentaRepository.sumCostoCompraByFechaBetween(
                        inicioAnteriorDateTime, finAnteriorDateTime)
                .subtract(devolucionRepository.sumCostoByPeriodo(
                        inicioAnteriorDateTime, finAnteriorDateTime, Devolucion.Estado.aprobada));
        BigDecimal mermasAnterior = calcularMermas(inicioAnterior, finAnterior);
        BigDecimal margenBrutoAnterior = ingresosAnterior.subtract(costosAnterior);
        BigDecimal margenNetoAnterior = margenBrutoAnterior.subtract(mermasAnterior);

        reporte.setVariacionIngresos(calcularVariacion(reporte.getIngresosTotales(), ingresosAnterior));
        reporte.setVariacionCostos(calcularVariacion(reporte.getCostoVentas(), costosAnterior));
        reporte.setVariacionMermas(calcularVariacion(reporte.getMermas(), mermasAnterior));
        reporte.setVariacionMargenBruto(calcularVariacion(reporte.getMargenBruto(), margenBrutoAnterior));
        reporte.setVariacionMargenNeto(calcularVariacion(reporte.getMargenNeto(), margenNetoAnterior));
    }

    private BigDecimal calcularVariacion(BigDecimal actual, BigDecimal anterior) {
        if (anterior == null || anterior.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        BigDecimal valorActual = actual == null ? BigDecimal.ZERO : actual;
        return valorActual.subtract(anterior)
                .divide(anterior, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100));
    }

    private String determinarGranularidad(LocalDate fechaInicio, LocalDate fechaFin) {
        long dias = ChronoUnit.DAYS.between(fechaInicio, fechaFin) + 1;
        return dias > 92 ? "mes" : "dia";
    }

    private List<ReporteRentabilidadResponse.SerieTemporal> construirSerieTemporal(
            LocalDate fechaInicio, LocalDate fechaFin, String granularidad) {
        Map<String, ReporteRentabilidadResponse.SerieTemporal> series = new LinkedHashMap<>();
        boolean porMes = "mes".equals(granularidad);
        DateTimeFormatter formatoMes = DateTimeFormatter.ofPattern("yyyy-MM");
        LocalDate cursor = porMes ? fechaInicio.withDayOfMonth(1) : fechaInicio;
        while (!cursor.isAfter(fechaFin)) {
            String periodo = porMes ? cursor.format(formatoMes) : cursor.toString();
            series.put(periodo, ReporteRentabilidadResponse.SerieTemporal.builder()
                    .periodo(periodo)
                    .ingresos(BigDecimal.ZERO)
                    .costos(BigDecimal.ZERO)
                    .build());
            cursor = porMes ? cursor.withDayOfMonth(1).plusMonths(1) : cursor.plusDays(1);
        }

        LocalDateTime inicioDateTime = fechaInicio.atStartOfDay();
        LocalDateTime finDateTime = fechaFin.atTime(23, 59, 59);
        List<ValorPeriodoProjection> ingresos = porMes
                ? ventaRepository.findIngresosRentabilidadPorMes(inicioDateTime, finDateTime)
                : ventaRepository.findIngresosRentabilidadPorDia(inicioDateTime, finDateTime);
        List<ValorPeriodoProjection> costos = porMes
                ? detalleVentaRepository.findCostosRentabilidadPorMes(inicioDateTime, finDateTime)
                : detalleVentaRepository.findCostosRentabilidadPorDia(inicioDateTime, finDateTime);

        aplicarSerie(series, ingresos, true, porMes);
        aplicarSerie(series, costos, false, porMes);
        return new ArrayList<>(series.values());
    }

    private void aplicarSerie(Map<String, ReporteRentabilidadResponse.SerieTemporal> series,
                              List<ValorPeriodoProjection> filas, boolean ingresos, boolean porMes) {
        DateTimeFormatter formatoMes = DateTimeFormatter.ofPattern("yyyy-MM");
        for (ValorPeriodoProjection fila : filas) {
            String periodo = clavePeriodo(fila.getPeriodo(), porMes, formatoMes);
            ReporteRentabilidadResponse.SerieTemporal serie = series.get(periodo);
            if (serie == null) {
                continue;
            }
            BigDecimal total = fila.getTotal() == null ? BigDecimal.ZERO : fila.getTotal();
            if (ingresos) {
                serie.setIngresos(total);
            } else {
                serie.setCostos(total);
            }
        }
    }

    private String clavePeriodo(Object valor, boolean porMes, DateTimeFormatter formatoMes) {
        Object fecha = valor;
        if (fecha instanceof java.sql.Date sqlDate) {
            fecha = sqlDate.toLocalDate();
        }
        if (fecha instanceof LocalDate localDate && porMes) {
            return localDate.format(formatoMes);
        }
        return String.valueOf(fecha);
    }

    private List<ReporteRentabilidadResponse.ProductoMargen> mapearProductosMargen(
            List<ProductoMargenProjection> filas) {
        List<ReporteRentabilidadResponse.ProductoMargen> productos = new ArrayList<>();
        for (ProductoMargenProjection fila : filas) {
            productos.add(ReporteRentabilidadResponse.ProductoMargen.builder()
                    .productoId(fila.getProductoId())
                    .productoNombre(fila.getProductoNombre())
                    .categoriaNombre(fila.getCategoriaNombre())
                    .ingresos(fila.getIngresos() == null ? BigDecimal.ZERO : fila.getIngresos())
                    .costos(fila.getCostos() == null ? BigDecimal.ZERO : fila.getCostos())
                    .margen(fila.getMargen() == null ? BigDecimal.ZERO : fila.getMargen())
                    .unidadesVendidas(fila.getUnidadesVendidas() == null ? 0L : fila.getUnidadesVendidas())
                    .build());
        }
        return productos;
    }

    /**
     * Calcula el total de mermas (pérdidas por caducidad y deterioro) en el período.
     */
    private BigDecimal calcularMermas(LocalDate fechaInicio, LocalDate fechaFin) {
        BigDecimal totalMermas = BigDecimal.ZERO;

        // 1. Mermas registradas en movimientos_stock (tipo 'merma')
        LocalDateTime inicioDateTime = fechaInicio.atStartOfDay();
        LocalDateTime finDateTime = fechaFin.atTime(23, 59, 59);

        // Obtener sumatoria de mermas de movimientos_stock
        // Nota: Necesitamos un método en MovimientoStockRepository para sumar por tipo y fecha
        // Si no existe, podemos implementar una consulta directa o usar un método existente.
        // Usaremos un método asumido: sumCantidadByTipoMovimientoAndFechaBetween
        // (debe devolver el costo unitario * cantidad de las mermas)
        // Como no lo tenemos definido, lo calculamos manualmente.
        List<MovimientoStock> movimientosMerma = movimientoStockRepository
                .findByTipoMovimientoAndFechaBetween(MovimientoStock.TipoMovimiento.merma, inicioDateTime, finDateTime);

        for (MovimientoStock m : movimientosMerma) {
            if (m.getCostoUnitario() != null) {
                totalMermas = totalMermas.add(m.getCostoUnitario().multiply(BigDecimal.valueOf(m.getCantidad())));
            } else {
                // Si no tiene costo unitario, usamos el precio de compra del lote
                Lote lote = m.getLote();
                if (lote != null) {
                    totalMermas = totalMermas.add(lote.getPrecioCompra().multiply(BigDecimal.valueOf(m.getCantidad())));
                }
            }
        }

        // 2. Productos que caducaron en el período (lotes marcados como vencidos)
        List<Lote> lotesVencidos = loteRepository.findByFechaVencimientoBetweenAndEstado(
                fechaInicio, fechaFin, Lote.EstadoLote.vencido);

        for (Lote lote : lotesVencidos) {
            totalMermas = totalMermas.add(lote.getPrecioCompra().multiply(BigDecimal.valueOf(lote.getCantidad())));
        }

        return totalMermas;
    }

    /**
     * Calcula la rentabilidad desglosada por categoría.
     */
    private List<ReporteRentabilidadResponse.RentabilidadCategoria> calcularRentabilidadPorCategoria(
            LocalDateTime inicio, LocalDateTime fin) {

        // Obtener todos los detalles de venta con su producto y categoría
        // Nota: Este método debe existir en DetalleVentaRepository.
        // Simulamos la lógica con una consulta.
        List<Object[]> resultados = detalleVentaRepository.findRentabilidadPorCategoria(inicio, fin);

        Map<String, ReporteRentabilidadResponse.RentabilidadCategoria> mapa = new HashMap<>();

        for (Object[] row : resultados) {
            String categoriaNombre = (String) row[0];
            BigDecimal ingresos = (BigDecimal) row[1];
            BigDecimal costos = (BigDecimal) row[2];

            ReporteRentabilidadResponse.RentabilidadCategoria cat = mapa.getOrDefault(categoriaNombre,
                    ReporteRentabilidadResponse.RentabilidadCategoria.builder()
                            .categoriaNombre(categoriaNombre)
                            .ingresos(BigDecimal.ZERO)
                            .costos(BigDecimal.ZERO)
                            .build());

            cat.setIngresos(cat.getIngresos().add(ingresos));
            cat.setCostos(cat.getCostos().add(costos));
            cat.setMargen(cat.getIngresos().subtract(cat.getCostos()));
            mapa.put(categoriaNombre, cat);
        }

        return new ArrayList<>(mapa.values());
    }

    // ==============================
    // ESTADÍSTICAS DE VENTAS (RF13)
    // ==============================

    @Override
    public EstadisticasVentasResponse generarEstadisticasVentas(LocalDateTime inicio, LocalDateTime fin) {
        log.info("Generando estadísticas de ventas desde {} hasta {}", inicio, fin);

        // 1. Resumen general
        BigDecimal totalVentas = ventaRepository.sumTotalByFechaBetweenAndEstado(inicio, fin, Venta.EstadoVenta.completada);
        Long totalTransacciones = ventaRepository.countByFechaBetweenAndEstado(inicio, fin, Venta.EstadoVenta.completada);
        BigDecimal ticketPromedio = totalTransacciones > 0 ?
                totalVentas.divide(BigDecimal.valueOf(totalTransacciones), 2, RoundingMode.HALF_UP) :
                BigDecimal.ZERO;

        // 2. Distribución por medio de pago
        List<Object[]> distribucionPagos = ventaRepository.findTotalVentasAgrupadoPorMedioPago(inicio, fin, Venta.EstadoVenta.completada);

        // 3. Productos más vendidos
        List<Object[]> topProductos = detalleVentaRepository.findTopProductosVendidos(inicio, fin, 10);

        // 4. Tendencia diaria
        List<Object[]> tendenciaDiaria = ventaRepository.findTotalVentasAgrupadoPorDia(
                inicio, fin, Venta.EstadoVenta.completada);

        // 5. Comparativa con período anterior (opcional)
        // Calcular período anterior (misma duración)
        LocalDateTime inicioAnterior = inicio.minusDays(inicio.until(fin, java.time.temporal.ChronoUnit.DAYS) + 1);
        LocalDateTime finAnterior = inicio.minusSeconds(1);
        BigDecimal totalAnterior = ventaRepository.sumTotalByFechaBetweenAndEstado(
                inicioAnterior, finAnterior, Venta.EstadoVenta.completada);
        BigDecimal variacion = totalAnterior.compareTo(BigDecimal.ZERO) != 0 ?
                totalVentas.subtract(totalAnterior).divide(totalAnterior, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)) :
                BigDecimal.ZERO;

        return EstadisticasVentasResponse.builder()
                .fechaInicio(inicio)
                .fechaFin(fin)
                .totalVentas(totalVentas)
                .totalTransacciones(totalTransacciones)
                .ticketPromedio(ticketPromedio)
                .distribucionMediosPago(convertirDistribucion(distribucionPagos))
                .productosMasVendidos(convertirTopProductos(topProductos))
                .tendenciaDiaria(convertirTendencia(tendenciaDiaria))
                .variacionPorcentual(variacion)
                .build();
    }

    @Override
    public EstadisticasVentasResponse generarEstadisticasPorPeriodo(String periodo, LocalDate fechaReferencia) {
        LocalDateTime inicio, fin;

        switch (periodo.toLowerCase()) {
            case "dia":
                inicio = fechaReferencia.atStartOfDay();
                fin = fechaReferencia.atTime(23, 59, 59);
                break;
            case "semana":
                inicio = fechaReferencia.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).atStartOfDay();
                fin = fechaReferencia.with(TemporalAdjusters.nextOrSame(java.time.DayOfWeek.SUNDAY)).atTime(23, 59, 59);
                break;
            case "mes":
                inicio = fechaReferencia.with(TemporalAdjusters.firstDayOfMonth()).atStartOfDay();
                fin = fechaReferencia.with(TemporalAdjusters.lastDayOfMonth()).atTime(23, 59, 59);
                break;
            default:
                throw new IllegalArgumentException("Período inválido. Use 'dia', 'semana' o 'mes'.");
        }

        return generarEstadisticasVentas(inicio, fin);
    }

    // ==============================
    // PRODUCTOS MÁS VENDIDOS
    // ==============================

    @Override
    public List<Object[]> obtenerProductosMasVendidos(LocalDateTime inicio, LocalDateTime fin, int limite) {
        log.info("Obteniendo top {} productos más vendidos entre {} y {}", limite, inicio, fin);
        return detalleVentaRepository.findTopProductosVendidos(inicio, fin, limite);
    }

    // ==============================
    // REPORTE DE STOCK Y VENCIMIENTOS
    // ==============================

    @Override
    public List<Object[]> generarReporteStockYVencimientos() {
        log.info("Generando reporte de stock y vencimientos");

        List<Object[]> resultados = new ArrayList<>();

        // Obtener todos los productos
        List<Producto> productos = productoRepository.findAll();

        for (Producto producto : productos) {
            // Calcular stock total
            Integer stockTotal = loteRepository.sumCantidadByProductoIdAndEstado(
                    producto.getId(), Lote.EstadoLote.activo);

            // Obtener lotes próximos a vencer (30 días)
            LocalDate hoy = LocalDate.now();
            LocalDate limite = hoy.plusDays(30);
            List<Lote> lotesProximos = loteRepository.findByFechaVencimientoBetweenAndEstado(
                    hoy, limite, Lote.EstadoLote.activo);

            String alerta = "OK";
            if (stockTotal == 0) {
                alerta = "SIN STOCK";
            } else if (stockTotal < producto.getStockMinimo()) {
                alerta = "STOCK BAJO";
            } else if (!lotesProximos.isEmpty()) {
                alerta = "PRÓXIMO A VENCER (" + lotesProximos.size() + " lotes)";
            }

            resultados.add(new Object[]{
                    producto.getId(),
                    producto.getNombre(),
                    stockTotal,
                    producto.getStockMinimo(),
                    alerta,
                    lotesProximos.isEmpty() ? null : lotesProximos.get(0).getFechaVencimiento()
            });
        }

        return resultados;
    }

    // ==============================
    // REPORTE DE ROTACIÓN Y PERMANENCIA (RF15)
    // ==============================

    @Override
    @Transactional
    public ReporteRotacionPermanenciaResponse generarReporteRotacionPermanencia(LocalDate fechaInicio,
                                                                                  LocalDate fechaFin,
                                                                                  Integer categoriaId) {
        return generarReporte(fechaInicio, fechaFin, categoriaId, 0, 0, null, false);
    }

    @Override
    @Transactional
    public ReporteRotacionPermanenciaResponse generarReporteRotacionPermanenciaPaginado(
            LocalDate fechaInicio, LocalDate fechaFin, Integer categoriaId, int page, int size, String orden) {
        validarPaginacion(page, size);
        return generarReporte(fechaInicio, fechaFin, categoriaId, page, size, orden, true);
    }

    private ReporteRotacionPermanenciaResponse generarReporte(LocalDate fechaInicio, LocalDate fechaFin,
                                                               Integer categoriaId, int page, int size,
                                                               String orden, boolean paginado) {
        validarFechas(fechaInicio, fechaFin);
        log.info("Generando reporte de rotación y permanencia desde {} hasta {}, categoría {}, página {}",
                fechaInicio, fechaFin, categoriaId, paginado ? page : "completa");

        int diasSinVentasBaja = umbralesRotacionProvider.obtenerDiasSinVentasBaja();
        BigDecimal corteAlta = umbralesRotacionProvider.obtenerCorteRotacionAlta();
        BigDecimal corteMedia = umbralesRotacionProvider.obtenerCorteRotacionMedia();

        LocalDate hoy = LocalDate.now();
        LocalDateTime inicio = fechaInicio.atStartOfDay();
        LocalDateTime fin = fechaFin.atTime(23, 59, 59);
        LocalDateTime fechaCorteBaja = hoy.minusDays(diasSinVentasBaja).atStartOfDay();
        LocalDateTime fechaMinimaConsulta = inicio.isBefore(fechaCorteBaja) ? inicio : fechaCorteBaja;
        long diasPeriodo = Math.max(1L, ChronoUnit.DAYS.between(fechaInicio, fechaFin) + 1);
        OrdenReporte ordenReporte = paginado ? parsearOrden(orden) : new OrdenReporte("productoNombre", true);

        ReporteRotacionPermanenciaResponse.ResumenRotacion resumen = construirResumen(
                detalleVentaRepository.findResumenRotacion(inicio, fin, fechaMinimaConsulta, fechaCorteBaja,
                        hoy, diasPeriodo, corteAlta, corteMedia, categoriaId));

        int tamanoPagina = paginado
                ? size
                : Math.max(1, (int) Math.max(resumen.getTotalProductos(), resumen.getTotalLotes()));
        int pagina = paginado ? page : 0;
        int offset = pagina * tamanoPagina;

        List<ItemRotacionProjection> productos = detalleVentaRepository.findPaginaProductos(
                inicio, fin, fechaMinimaConsulta, fechaCorteBaja, hoy, diasPeriodo, corteAlta, corteMedia,
                categoriaId, ordenReporte.campo(), ordenReporte.ascendente() ? 1 : 0, tamanoPagina, offset);
        List<ItemRotacionProjection> lotes = detalleVentaRepository.findPaginaLotes(
                inicio, fin, fechaMinimaConsulta, fechaCorteBaja, hoy, diasPeriodo, corteAlta, corteMedia,
                categoriaId, ordenReporte.campo(), ordenReporte.ascendente() ? 1 : 0, tamanoPagina, offset);

        return ReporteRotacionPermanenciaResponse.builder()
                .fechaInicio(fechaInicio)
                .fechaFin(fechaFin)
                .fechaGeneracion(hoy)
                .categoriaId(categoriaId)
                .diasSinVentasBaja(diasSinVentasBaja)
                .corteRotacionAltaUnidadesDia(corteAlta)
                .corteRotacionMediaUnidadesDia(corteMedia)
                .totalProductos((int) resumen.getTotalProductos())
                .totalLotes((int) resumen.getTotalLotes())
                .productos(productos.stream().map(this::mapearItem).toList())
                .lotes(lotes.stream().map(this::mapearItem).toList())
                .pagina(pagina)
                .tamanoPagina(tamanoPagina)
                .totalPaginasProductos(calcularTotalPaginas(resumen.getTotalProductos(), tamanoPagina))
                .totalPaginasLotes(calcularTotalPaginas(resumen.getTotalLotes(), tamanoPagina))
                .resumen(resumen)
                .build();
    }

    private void validarFechas(LocalDate fechaInicio, LocalDate fechaFin) {
        if (fechaInicio == null || fechaFin == null) {
            throw new IllegalArgumentException("Las fechas del reporte son obligatorias");
        }
        if (fechaInicio.isAfter(fechaFin)) {
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la fecha de fin");
        }
    }

    private void validarPaginacion(int page, int size) {
        if (page < 0 || size < 1 || size > 200) {
            throw new IllegalArgumentException("La paginación debe usar page >= 0 y 1 <= size <= 200");
        }
        if (page > Integer.MAX_VALUE / size) {
            throw new IllegalArgumentException("El desplazamiento solicitado es demasiado grande");
        }
    }

    private OrdenReporte parsearOrden(String orden) {
        if (orden == null || orden.isBlank()) {
            return new OrdenReporte("productoNombre", true);
        }
        String[] partes = orden.split(",", 2);
        String campo = partes[0].trim();
        Set<String> camposPermitidos = Set.of("productoNombre", "lote", "categoriaNombre", "unidadesVendidas",
                "unidadesPorDia", "diasAlmacenado", "diasSinVentas", "rotacion", "fechaIngreso");
        if (!camposPermitidos.contains(campo)) {
            throw new IllegalArgumentException("Campo de orden no soportado: " + campo);
        }
        boolean ascendente = partes.length == 1 || !"desc".equalsIgnoreCase(partes[1].trim());
        return new OrdenReporte(campo, ascendente);
    }

    private ReporteRotacionPermanenciaResponse.ResumenRotacion construirResumen(
            List<ResumenRotacionProjection> filas) {
        ReporteRotacionPermanenciaResponse.ResumenRotacion resumen =
                ReporteRotacionPermanenciaResponse.ResumenRotacion.builder().build();
        for (ResumenRotacionProjection fila : filas) {
            long cantidad = fila.getCantidad() == null ? 0L : fila.getCantidad();
            long unidades = fila.getUnidadesVendidas() == null ? 0L : fila.getUnidadesVendidas();
            boolean esProducto = "productos".equals(fila.getTipo());
            if (esProducto) {
                resumen.setTotalProductos(resumen.getTotalProductos() + cantidad);
                resumen.setUnidadesVendidasProductos(resumen.getUnidadesVendidasProductos() + unidades);
            } else {
                resumen.setTotalLotes(resumen.getTotalLotes() + cantidad);
                resumen.setUnidadesVendidasLotes(resumen.getUnidadesVendidasLotes() + unidades);
            }
            acumularClasificacion(resumen, esProducto, fila.getRotacion(), cantidad);
        }
        return resumen;
    }

    private void acumularClasificacion(ReporteRotacionPermanenciaResponse.ResumenRotacion resumen,
                                       boolean esProducto, String rotacion, long cantidad) {
        if ("Alta".equals(rotacion)) {
            if (esProducto) {
                resumen.setProductosAlta(resumen.getProductosAlta() + cantidad);
            } else {
                resumen.setLotesAlta(resumen.getLotesAlta() + cantidad);
            }
        } else if ("Media".equals(rotacion)) {
            if (esProducto) {
                resumen.setProductosMedia(resumen.getProductosMedia() + cantidad);
            } else {
                resumen.setLotesMedia(resumen.getLotesMedia() + cantidad);
            }
        } else {
            if (esProducto) {
                resumen.setProductosBaja(resumen.getProductosBaja() + cantidad);
            } else {
                resumen.setLotesBaja(resumen.getLotesBaja() + cantidad);
            }
        }
    }

    private int calcularTotalPaginas(long total, int size) {
        return (int) Math.ceil((double) total / size);
    }

    private ReporteRotacionPermanenciaResponse.ItemRotacion mapearItem(ItemRotacionProjection fila) {
        return ReporteRotacionPermanenciaResponse.ItemRotacion.builder()
                .productoId(fila.getProductoId())
                .productoNombre(fila.getProductoNombre())
                .codigoBarras(fila.getCodigoBarras())
                .loteId(fila.getLoteId())
                .lote(fila.getLote())
                .categoriaId(fila.getCategoriaId())
                .categoriaNombre(fila.getCategoriaNombre())
                .fechaIngreso(toLocalDate(fila.getFechaIngreso()))
                .diasAlmacenado(fila.getDiasAlmacenado() == null ? 0 : fila.getDiasAlmacenado())
                .unidadesVendidas(fila.getUnidadesVendidas() == null ? 0L : fila.getUnidadesVendidas())
                .unidadesPorDia(fila.getUnidadesPorDia() == null ? BigDecimal.ZERO : fila.getUnidadesPorDia())
                .ultimaVenta(toLocalDateTime(fila.getUltimaVenta()))
                .diasSinVentas(fila.getDiasSinVentas() == null ? null : fila.getDiasSinVentas().longValue())
                .rotacion(fila.getRotacion())
                .build();
    }

    private LocalDate toLocalDate(Object valor) {
        if (valor == null) {
            return null;
        }
        if (valor instanceof LocalDate fecha) {
            return fecha;
        }
        if (valor instanceof java.sql.Date fecha) {
            return fecha.toLocalDate();
        }
        return LocalDate.parse(valor.toString().substring(0, 10));
    }

    private LocalDateTime toLocalDateTime(Object valor) {
        if (valor == null) {
            return null;
        }
        if (valor instanceof LocalDateTime fechaHora) {
            return fechaHora;
        }
        if (valor instanceof java.sql.Timestamp fechaHora) {
            return fechaHora.toLocalDateTime();
        }
        return LocalDateTime.parse(valor.toString().replace(' ', 'T'));
    }

    private record OrdenReporte(String campo, boolean ascendente) {
    }


    // ==============================
    // MÉTODOS AUXILIARES (Conversión de datos)
    // ==============================

    private List<EstadisticasVentasResponse.DistribucionPago> convertirDistribucion(List<Object[]> data) {
        List<EstadisticasVentasResponse.DistribucionPago> list = new ArrayList<>();
        for (Object[] row : data) {
            list.add(EstadisticasVentasResponse.DistribucionPago.builder()
                    .medioPago((Venta.MedioPago) row[0])
                    .total((BigDecimal) row[1])
                    .cantidadTransacciones(((Number) row[2]).longValue())
                    .build());
        }
        return list;
    }

    private List<EstadisticasVentasResponse.ProductoTop> convertirTopProductos(List<Object[]> data) {
        List<EstadisticasVentasResponse.ProductoTop> list = new ArrayList<>();
        for (Object[] row : data) {
            list.add(EstadisticasVentasResponse.ProductoTop.builder()
                    .productoId((Integer) row[0])
                    .productoNombre((String) row[1])
                    .cantidadVendida(((Number) row[2]).intValue())
                    .totalFacturado((BigDecimal) row[3])
                    .build());
        }
        return list;
    }

    private List<EstadisticasVentasResponse.TendenciaDiaria> convertirTendencia(List<Object[]> data) {
        List<EstadisticasVentasResponse.TendenciaDiaria> list = new ArrayList<>();
        for (Object[] row : data) {
            list.add(EstadisticasVentasResponse.TendenciaDiaria.builder()
            		.fecha(((java.sql.Date) row[0]).toLocalDate())
                    .total((BigDecimal) row[1])
                    .build());
        }
        return list;
    }
}