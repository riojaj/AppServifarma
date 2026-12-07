package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.projection.ConteosVencimientoProjection;
import com.example.proyecto.app.dto.projection.DistribucionPagoProjection;
import com.example.proyecto.app.dto.projection.ProductoMargenProjection;
import com.example.proyecto.app.dto.projection.ResumenDevolucionCategoriaProjection;
import com.example.proyecto.app.dto.projection.ResumenDevolucionProjection;
import com.example.proyecto.app.dto.projection.ResumenDetalleCategoriaProjection;
import com.example.proyecto.app.dto.projection.ResumenVentaProjection;
import com.example.proyecto.app.dto.projection.SerieDiariaProjection;
import com.example.proyecto.app.dto.projection.ValorPeriodoProjection;
import com.example.proyecto.app.dto.response.IndicadoresGerencialesResponse;
import com.example.proyecto.app.dto.response.ReporteRotacionPermanenciaResponse;
import com.example.proyecto.app.entity.Categoria;
import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.repository.CategoriaRepository;
import com.example.proyecto.app.repository.DetalleVentaRepository;
import com.example.proyecto.app.repository.DevolucionRepository;
import com.example.proyecto.app.repository.LoteRepository;
import com.example.proyecto.app.repository.ProductoRepository;
import com.example.proyecto.app.repository.VentaPagoRepository;
import com.example.proyecto.app.repository.VentaRepository;
import com.example.proyecto.app.service.ComprobanteConfiguracionService;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.service.IndicadoresGerencialesService;
import com.example.proyecto.app.service.ParametroSistemaService;
import com.example.proyecto.app.service.ReporteService;
import com.example.proyecto.app.service.VentaPagoService;
import com.example.proyecto.app.util.ReportePdfGenerator;
import com.example.proyecto.app.util.SecurityUtils;
import com.lowagie.text.DocumentException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;

/**
 * Panel de indicadores gerenciales (RF38).
 *
 * <p>Las cifras del rango reutilizan las mismas definiciones que
 * Estadísticas y Rentabilidad: ventas netas = ventas completadas menos
 * devoluciones aprobadas, y costo de lo vendido calculado en
 * {@link CalculoCostoYMermas} (unidades x costo unitario del lote de
 * origen, menos el costo devuelto), para que los números coincidan.</p>
 *
 * <p>Sin transacción de larga duración: cada consulta agregada abre su
 * propia transacción de lectura en el repositorio y las secciones
 * independientes se calculan en paralelo con el ejecutor acotado del
 * proyecto.</p>
 */
@Slf4j
@Service
public class IndicadoresGerencialesServiceImpl implements IndicadoresGerencialesService {

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final String CLAVE_UMBRAL_ALTA = "alerta_vencimiento_dias_alta";
    private static final String CLAVE_UMBRAL_MEDIA = "alerta_vencimiento_dias_media";
    private static final String CLAVE_UMBRAL_BAJA = "alerta_vencimiento_dias_baja";
    private static final int DEFECTO_UMBRAL_ALTA = 30;
    private static final int DEFECTO_UMBRAL_MEDIA = 60;
    private static final int DEFECTO_UMBRAL_BAJA = 90;
    private static final long LIMITE_AVISO_MS = 3000L;

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final DevolucionRepository devolucionRepository;
    private final ProductoRepository productoRepository;
    private final LoteRepository loteRepository;
    private final VentaPagoRepository ventaPagoRepository;
    private final CategoriaRepository categoriaRepository;
    private final ReporteService reporteService;
    private final VentaPagoService ventaPagoService;
    private final ParametroSistemaService parametroSistemaService;
    private final ComprobanteConfiguracionService comprobanteConfiguracionService;
    private final AuditoriaRegistroService auditoriaRegistroService;
    private final SecurityUtils securityUtils;
    private final CalculoCostoYMermas calculoCostoYMermas;
    private final Executor ejecutor;

    public IndicadoresGerencialesServiceImpl(VentaRepository ventaRepository,
                                             DetalleVentaRepository detalleVentaRepository,
                                             DevolucionRepository devolucionRepository,
                                             ProductoRepository productoRepository,
                                             LoteRepository loteRepository,
                                             VentaPagoRepository ventaPagoRepository,
                                             CategoriaRepository categoriaRepository,
                                             ReporteService reporteService,
                                             VentaPagoService ventaPagoService,
                                             ParametroSistemaService parametroSistemaService,
                                             ComprobanteConfiguracionService comprobanteConfiguracionService,
                                             AuditoriaRegistroService auditoriaRegistroService,
                                             SecurityUtils securityUtils,
                                             CalculoCostoYMermas calculoCostoYMermas,
                                             @Qualifier("taskExecutor") Executor ejecutor) {
        this.ventaRepository = ventaRepository;
        this.detalleVentaRepository = detalleVentaRepository;
        this.devolucionRepository = devolucionRepository;
        this.productoRepository = productoRepository;
        this.loteRepository = loteRepository;
        this.ventaPagoRepository = ventaPagoRepository;
        this.categoriaRepository = categoriaRepository;
        this.reporteService = reporteService;
        this.ventaPagoService = ventaPagoService;
        this.parametroSistemaService = parametroSistemaService;
        this.comprobanteConfiguracionService = comprobanteConfiguracionService;
        this.auditoriaRegistroService = auditoriaRegistroService;
        this.securityUtils = securityUtils;
        this.calculoCostoYMermas = calculoCostoYMermas;
        this.ejecutor = ejecutor;
    }

    private record CategoriaResuelta(Integer id, String nombre) {
    }

    private record DatosRango(IndicadoresGerencialesResponse.ResumenRango resumen,
                              String granularidad,
                              List<IndicadoresGerencialesResponse.PuntoSerie> serie,
                              List<IndicadoresGerencialesResponse.ProductoTop> topProductos) {
    }

    private record DatosPagos(List<IndicadoresGerencialesResponse.MedioPagoResumen> reales,
                              IndicadoresGerencialesResponse.ResumenPagosSimulados simulados,
                              boolean facturacionSimulada) {
    }

    @Override
    public IndicadoresGerencialesResponse obtenerIndicadores(LocalDate fechaInicio, LocalDate fechaFin,
                                                             Integer categoriaId, String categoria) {
        long inicioNano = System.nanoTime();
        LocalDate hoy = LocalDate.now(ZONA_LIMA);
        CategoriaResuelta categoriaResuelta = resolverCategoria(categoriaId, categoria);
        LocalDate inicio = fechaInicio == null ? hoy.withDayOfMonth(1) : fechaInicio;
        LocalDate fin = fechaFin == null ? hoy : fechaFin;
        validarRango(inicio, fin);

        LocalDateTime inicioDt = inicio.atStartOfDay();
        LocalDateTime finExclusivo = fin.plusDays(1).atStartOfDay();
        Integer catId = categoriaResuelta.id();

        CompletableFuture<DatosRango> futuroRango = CompletableFuture.supplyAsync(
                () -> calcularDatosRango(inicio, fin, inicioDt, finExclusivo, catId), ejecutor);
        CompletableFuture<IndicadoresGerencialesResponse.KpisFijos> futuroKpis = CompletableFuture.supplyAsync(
                () -> calcularKpisFijos(hoy), ejecutor);
        CompletableFuture<DatosPagos> futuroPagos = CompletableFuture.supplyAsync(
                () -> calcularPagos(inicioDt, finExclusivo, catId), ejecutor);
        CompletableFuture<IndicadoresGerencialesResponse.Vencimientos> futuroVencimientos = CompletableFuture.supplyAsync(
                () -> calcularVencimientos(hoy), ejecutor);
        CompletableFuture<IndicadoresGerencialesResponse.StockBajo> futuroStockBajo = CompletableFuture.supplyAsync(
                () -> calcularStockBajo(), ejecutor);
        CompletableFuture<IndicadoresGerencialesResponse.RotacionIndicadores> futuroRotacion = CompletableFuture.supplyAsync(
                () -> calcularRotacion(inicio, fin, catId), ejecutor);

        DatosRango datosRango = obtenerResultado(futuroRango, "el resumen del rango");
        IndicadoresGerencialesResponse.KpisFijos kpis = obtenerResultado(futuroKpis, "los KPI fijos");
        DatosPagos datosPagos = obtenerResultado(futuroPagos, "las ventas por medio de pago");
        IndicadoresGerencialesResponse.Vencimientos vencimientos = obtenerResultado(futuroVencimientos, "los vencimientos");
        IndicadoresGerencialesResponse.StockBajo stockBajo = obtenerResultado(futuroStockBajo, "el stock bajo");
        IndicadoresGerencialesResponse.RotacionIndicadores rotacion = obtenerResultado(futuroRotacion, "la rotación");

        long duracionMs = (System.nanoTime() - inicioNano) / 1_000_000L;
        IndicadoresGerencialesResponse respuesta = IndicadoresGerencialesResponse.builder()
                .fechaInicio(inicio)
                .fechaFin(fin)
                .categoriaId(catId)
                .categoriaNombre(categoriaResuelta.nombre())
                .fechaGeneracion(LocalDateTime.now(ZONA_LIMA))
                .zonaHoraria(ZONA_LIMA.getId())
                .duracionCalculoMs(duracionMs)
                .hayPagosSimulados(datosPagos.simulados().getTotal().compareTo(BigDecimal.ZERO) > 0)
                .facturacionSimulada(datosPagos.facturacionSimulada())
                .kpisFijos(kpis)
                .resumenRango(datosRango.resumen())
                .granularidadSerie(datosRango.granularidad())
                .serieVentas(datosRango.serie())
                .topProductos(datosRango.topProductos())
                .ventasPorMedioPago(datosPagos.reales())
                .pagosSimulados(datosPagos.simulados())
                .vencimientos(vencimientos)
                .stockBajo(stockBajo)
                .rotacion(rotacion)
                .build();

        if (duracionMs > LIMITE_AVISO_MS) {
            log.warn("Panel gerencial (RF38) de {} a {} tardó {} ms, por encima del objetivo de {} ms",
                    inicio, fin, duracionMs, LIMITE_AVISO_MS);
        } else {
            log.info("Panel gerencial (RF38) de {} a {} calculado en {} ms", inicio, fin, duracionMs);
        }
        return respuesta;
    }

    @Override
    public byte[] generarPdfIndicadores(LocalDate fechaInicio, LocalDate fechaFin,
                                         Integer categoriaId, String categoria) {
        IndicadoresGerencialesResponse panel = obtenerIndicadores(fechaInicio, fechaFin, categoriaId, categoria);
        String razonSocial = parametroSistemaService.obtenerValorPorClave("RAZON_SOCIAL");
        if (razonSocial == null || razonSocial.isBlank()) {
            razonSocial = "ServiFarma";
        }
        String usuario = usuarioActual();
        byte[] bytes;
        try {
            bytes = ReportePdfGenerator.generarPdfIndicadoresGerenciales(panel, razonSocial, usuario);
        } catch (DocumentException e) {
            log.error("No se pudo generar el PDF de indicadores gerenciales de {} a {}: {}",
                    panel.getFechaInicio(), panel.getFechaFin(), e.getMessage(), e);
            throw new BusinessException("No se pudo generar el PDF de indicadores gerenciales.", e);
        }

        // Auditoría (RF34) solo de la exportación a PDF, no de las consultas normales.
        try {
            auditoriaRegistroService.registrar(
                    AuditoriaEvento.Accion.EXPORTACION_INDICADORES_PDF,
                    "INDICADORES_GERENCIALES",
                    "Exportación a PDF del panel de indicadores gerenciales (RF38) generada por " + usuario,
                    null,
                    "Rango: " + panel.getFechaInicio() + " a " + panel.getFechaFin()
                            + (panel.getCategoriaId() == null ? "" : ", categoría: " + panel.getCategoriaNombre()),
                    "PDF:" + panel.getFechaInicio() + "_" + panel.getFechaFin());
        } catch (DataAccessException e) {
            log.error("No se pudo registrar la auditoría de la exportación del panel gerencial: {}",
                    e.getMessage(), e);
        }
        log.info("PDF de indicadores gerenciales (RF38) generado por {} para el rango {} a {}",
                usuario, panel.getFechaInicio(), panel.getFechaFin());
        return bytes;
    }

    // ================================================================
    // Validación de parámetros
    // ================================================================

    private void validarRango(LocalDate inicio, LocalDate fin) {
        if (inicio.isAfter(fin)) {
            throw new ParametroInvalidoException("La fecha de inicio no puede ser posterior a la fecha de fin.");
        }
        if (fin.isAfter(inicio.plusMonths(12).minusDays(1))) {
            throw new ParametroInvalidoException("El rango no puede superar los 12 meses.");
        }
    }

    private CategoriaResuelta resolverCategoria(Integer categoriaId, String categoria) {
        CategoriaResuelta porTexto = null;
        if (categoria != null && !categoria.isBlank()) {
            String texto = categoria.trim();
            if (texto.matches("\\d+")) {
                int id;
                try {
                    id = Integer.parseInt(texto);
                } catch (NumberFormatException e) {
                    log.warn("Categoría numérica fuera de rango: {}", texto, e);
                    throw new ParametroInvalidoException("La categoría indicada no existe: " + texto, e);
                }
                Categoria encontrada = categoriaRepository.findById(id)
                        .orElseThrow(() -> new ParametroInvalidoException(
                                "La categoría indicada no existe (ID " + id + ")."));
                porTexto = new CategoriaResuelta(encontrada.getId(), encontrada.getNombre());
            } else {
                Categoria encontrada = categoriaRepository.findByNombreIgnoreCase(texto)
                        .orElseThrow(() -> new ParametroInvalidoException(
                                "La categoría indicada no existe: " + texto));
                porTexto = new CategoriaResuelta(encontrada.getId(), encontrada.getNombre());
            }
        }
        if (categoriaId == null) {
            return porTexto == null ? new CategoriaResuelta(null, null) : porTexto;
        }
        Categoria encontrada = categoriaRepository.findById(categoriaId)
                .orElseThrow(() -> new ParametroInvalidoException(
                        "La categoría indicada no existe (ID " + categoriaId + ")."));
        if (porTexto != null && !porTexto.id().equals(encontrada.getId())) {
            throw new ParametroInvalidoException(
                    "Indique una sola categoría: el ID y el valor de categoría no coinciden.");
        }
        return new CategoriaResuelta(encontrada.getId(), encontrada.getNombre());
    }

    // ================================================================
    // KPI fijos (hoy y mes en curso, America/Lima, sin filtro de categoría)
    // ================================================================

    private IndicadoresGerencialesResponse.KpisFijos calcularKpisFijos(LocalDate hoy) {
        LocalDateTime inicioHoy = hoy.atStartOfDay();
        LocalDateTime inicioManana = hoy.plusDays(1).atStartOfDay();
        BigDecimal ventasHoy = ventasNetasSemio(inicioHoy, inicioManana);
        BigDecimal ventasAyer = ventasNetasSemio(hoy.minusDays(1).atStartOfDay(), inicioHoy);

        LocalDateTime inicioMes = hoy.withDayOfMonth(1).atStartOfDay();
        BigDecimal ventasMes = ventasNetasSemio(inicioMes, inicioManana);
        LocalDateTime inicioMesAnterior = hoy.withDayOfMonth(1).minusMonths(1).atStartOfDay();
        LocalDateTime finMesAnteriorExclusivo = hoy.minusMonths(1).plusDays(1).atStartOfDay();
        BigDecimal ventasMesAnterior = ventasNetasSemio(inicioMesAnterior, finMesAnteriorExclusivo);

        return IndicadoresGerencialesResponse.KpisFijos.builder()
                .ventasNetasHoy(ventasHoy)
                .ventasNetasAyer(ventasAyer)
                .variacionVentasHoyPorcentaje(variacion(ventasHoy, ventasAyer))
                .ventasNetasMesCurso(ventasMes)
                .ventasNetasMesAnteriorHastaMismaFecha(ventasMesAnterior)
                .variacionVentasMesPorcentaje(variacion(ventasMes, ventasMesAnterior))
                .build();
    }

    private BigDecimal ventasNetasSemio(LocalDateTime inicio, LocalDateTime finExclusivo) {
        ResumenVentaProjection ventas = ventaRepository.findResumenSemio(inicio, finExclusivo);
        ResumenDevolucionProjection devoluciones = devolucionRepository.findResumenSemio(inicio, finExclusivo);
        return redondear(nz(ventas.getTotal()).subtract(nz(devoluciones.getMonto())));
    }

    // ================================================================
    // Resumen del rango, serie y top de productos
    // ================================================================

    private DatosRango calcularDatosRango(LocalDate inicio, LocalDate fin,
                                          LocalDateTime inicioDt, LocalDateTime finExclusivo,
                                          Integer categoriaId) {
        BigDecimal ventasNetas;
        long transacciones;
        BigDecimal montoDevoluciones;
        long cantidadDevoluciones;

        if (categoriaId == null) {
            ResumenVentaProjection ventas = ventaRepository.findResumenSemio(inicioDt, finExclusivo);
            ResumenDevolucionProjection devoluciones = devolucionRepository.findResumenSemio(inicioDt, finExclusivo);
            montoDevoluciones = redondear(nz(devoluciones.getMonto()));
            ventasNetas = redondear(nz(ventas.getTotal())).subtract(montoDevoluciones);
            transacciones = ventas.getTransacciones() == null ? 0L : ventas.getTransacciones();
            cantidadDevoluciones = devoluciones.getCantidad() == null ? 0L : devoluciones.getCantidad();
        } else {
            ResumenDetalleCategoriaProjection detalle = detalleVentaRepository.findResumenCategoria(
                    inicioDt, finExclusivo, categoriaId);
            ResumenDevolucionCategoriaProjection devoluciones = devolucionRepository.findResumenCategoriaSemio(
                    inicioDt, finExclusivo, categoriaId);
            montoDevoluciones = redondear(nz(devoluciones.getMonto()));
            ventasNetas = redondear(nz(detalle.getIngresos())).subtract(montoDevoluciones);
            transacciones = detalle.getTransacciones() == null ? 0L : detalle.getTransacciones();
            cantidadDevoluciones = devoluciones.getCantidad() == null ? 0L : devoluciones.getCantidad();
        }

        BigDecimal costoVendido = calculoCostoYMermas.costoVendidoNeto(inicioDt, finExclusivo, categoriaId);
        BigDecimal montoMermas = calculoCostoYMermas.mermas(inicioDt, finExclusivo, categoriaId);
        BigDecimal utilidadBruta = redondear(ventasNetas.subtract(costoVendido));
        BigDecimal ticketPromedio = transacciones > 0
                ? redondear(ventasNetas.divide(BigDecimal.valueOf(transacciones), 2, RoundingMode.HALF_UP))
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal margen = ventasNetas.compareTo(BigDecimal.ZERO) == 0
                ? null
                : redondear(utilidadBruta.multiply(BigDecimal.valueOf(100))
                        .divide(ventasNetas, 2, RoundingMode.HALF_UP));

        IndicadoresGerencialesResponse.ResumenRango resumen = IndicadoresGerencialesResponse.ResumenRango.builder()
                .ventasNetas(redondear(ventasNetas))
                .cantidadTransacciones(transacciones)
                .ticketPromedio(ticketPromedio)
                .costoVendido(redondear(costoVendido))
                .utilidadBruta(utilidadBruta)
                .margenPorcentual(margen)
                .montoDevoluciones(montoDevoluciones)
                .cantidadDevoluciones(cantidadDevoluciones)
                .montoMermas(redondear(montoMermas))
                .build();

        String granularidad = granularidad(inicio, fin);
        List<IndicadoresGerencialesResponse.PuntoSerie> serie = construirSerie(
                inicio, fin, inicioDt, finExclusivo, categoriaId, granularidad);
        List<IndicadoresGerencialesResponse.ProductoTop> top = construirTopProductos(
                inicioDt, finExclusivo, categoriaId);
        return new DatosRango(resumen, granularidad, serie, top);
    }

    private String granularidad(LocalDate inicio, LocalDate fin) {
        long dias = ChronoUnit.DAYS.between(inicio, fin) + 1;
        if (dias <= 62) {
            return "dia";
        }
        if (dias <= 182) {
            return "semana";
        }
        return "mes";
    }

    private List<IndicadoresGerencialesResponse.PuntoSerie> construirSerie(
            LocalDate inicio, LocalDate fin, LocalDateTime inicioDt, LocalDateTime finExclusivo,
            Integer categoriaId, String granularidad) {
        Map<LocalDate, BigDecimal> netasPorDia = new LinkedHashMap<>();
        Map<LocalDate, Long> transaccionesPorDia = new LinkedHashMap<>();

        List<SerieDiariaProjection> ventasPorDia;
        List<ValorPeriodoProjection> devolucionesPorDia;
        if (categoriaId == null) {
            ventasPorDia = ventaRepository.findSerieDiariaGerencial(inicioDt, finExclusivo);
            devolucionesPorDia = devolucionRepository.findSerieDiariaSemio(inicioDt, finExclusivo);
        } else {
            ventasPorDia = detalleVentaRepository.findSerieDiariaCategoria(inicioDt, finExclusivo, categoriaId);
            devolucionesPorDia = devolucionRepository.findSerieDiariaCategoriaSemio(inicioDt, finExclusivo, categoriaId);
        }
        for (SerieDiariaProjection fila : ventasPorDia) {
            LocalDate fecha = toLocalDate(fila.getPeriodo());
            if (fecha == null) {
                continue;
            }
            netasPorDia.merge(fecha, nz(fila.getTotal()), BigDecimal::add);
            transaccionesPorDia.merge(fecha, fila.getTransacciones() == null ? 0L : fila.getTransacciones(), Long::sum);
        }
        for (ValorPeriodoProjection fila : devolucionesPorDia) {
            LocalDate fecha = toLocalDate(fila.getPeriodo());
            if (fecha == null) {
                continue;
            }
            netasPorDia.merge(fecha, nz(fila.getTotal()).negate(), BigDecimal::add);
        }

        Map<LocalDate, BigDecimal> netasPorBucket = new LinkedHashMap<>();
        Map<LocalDate, Long> transaccionesPorBucket = new LinkedHashMap<>();
        LocalDate cursor;
        if ("mes".equals(granularidad)) {
            cursor = inicio.withDayOfMonth(1);
            while (!cursor.isAfter(fin)) {
                netasPorBucket.put(cursor, BigDecimal.ZERO);
                transaccionesPorBucket.put(cursor, 0L);
                cursor = cursor.plusMonths(1);
            }
        } else if ("semana".equals(granularidad)) {
            cursor = inicio.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            while (!cursor.isAfter(fin)) {
                netasPorBucket.put(cursor, BigDecimal.ZERO);
                transaccionesPorBucket.put(cursor, 0L);
                cursor = cursor.plusWeeks(1);
            }
        } else {
            cursor = inicio;
            while (!cursor.isAfter(fin)) {
                netasPorBucket.put(cursor, BigDecimal.ZERO);
                transaccionesPorBucket.put(cursor, 0L);
                cursor = cursor.plusDays(1);
            }
        }

        for (LocalDate fecha = inicio; !fecha.isAfter(fin); fecha = fecha.plusDays(1)) {
            LocalDate bucket = claveBucket(fecha, granularidad);
            if (!netasPorBucket.containsKey(bucket)) {
                continue;
            }
            netasPorBucket.merge(bucket, netasPorDia.getOrDefault(fecha, BigDecimal.ZERO), BigDecimal::add);
            transaccionesPorBucket.merge(bucket, transaccionesPorDia.getOrDefault(fecha, 0L), Long::sum);
        }

        DateTimeFormatter formatoMes = DateTimeFormatter.ofPattern("yyyy-MM");
        List<IndicadoresGerencialesResponse.PuntoSerie> serie = new ArrayList<>();
        for (Map.Entry<LocalDate, BigDecimal> entrada : netasPorBucket.entrySet()) {
            LocalDate bucket = entrada.getKey();
            serie.add(IndicadoresGerencialesResponse.PuntoSerie.builder()
                    .periodo("mes".equals(granularidad) ? YearMonth.from(bucket).format(formatoMes) : bucket.toString())
                    .fechaInicio(bucket)
                    .ventasNetas(redondear(entrada.getValue()))
                    .cantidadTransacciones(transaccionesPorBucket.getOrDefault(bucket, 0L))
                    .build());
        }
        return serie;
    }

    private LocalDate claveBucket(LocalDate fecha, String granularidad) {
        if ("mes".equals(granularidad)) {
            return fecha.withDayOfMonth(1);
        }
        if ("semana".equals(granularidad)) {
            return fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        }
        return fecha;
    }

    private List<IndicadoresGerencialesResponse.ProductoTop> construirTopProductos(
            LocalDateTime inicioDt, LocalDateTime finExclusivo, Integer categoriaId) {
        List<IndicadoresGerencialesResponse.ProductoTop> top = new ArrayList<>();
        for (ProductoMargenProjection fila : detalleVentaRepository.findTopProductosGerencial(
                inicioDt, finExclusivo, categoriaId, 10)) {
            top.add(IndicadoresGerencialesResponse.ProductoTop.builder()
                    .productoId(fila.getProductoId())
                    .productoNombre(fila.getProductoNombre())
                    .unidadesVendidas(fila.getUnidadesVendidas() == null ? 0L : fila.getUnidadesVendidas())
                    .importe(redondear(fila.getIngresos()))
                    .costoVendido(redondear(fila.getCostos()))
                    .utilidadBruta(redondear(fila.getMargen()))
                    .build());
        }
        return top;
    }

    // ================================================================
    // Ventas por medio de pago (RF35) y pagos simulados
    // ================================================================

    private DatosPagos calcularPagos(LocalDateTime inicioDt, LocalDateTime finExclusivo, Integer categoriaId) {
        Map<String, IndicadoresGerencialesResponse.MedioPagoResumen> porMedio = new LinkedHashMap<>();
        for (Venta.MedioPago medio : Venta.MedioPago.values()) {
            porMedio.put(medio.name(), IndicadoresGerencialesResponse.MedioPagoResumen.builder()
                    .medioPago(medio.name())
                    .monto(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .cantidadOperaciones(0L)
                    .porcentaje(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .build());
        }
        BigDecimal totalReal = BigDecimal.ZERO;
        for (DistribucionPagoProjection fila : ventaPagoRepository.distribucionRealGerencial(
                inicioDt, finExclusivo, categoriaId)) {
            String medio = fila.getMedioPago() == null ? "" : fila.getMedioPago().trim().toLowerCase();
            IndicadoresGerencialesResponse.MedioPagoResumen resumen = porMedio.get(medio);
            if (resumen == null) {
                resumen = IndicadoresGerencialesResponse.MedioPagoResumen.builder()
                        .medioPago(medio)
                        .monto(BigDecimal.ZERO)
                        .cantidadOperaciones(0L)
                        .porcentaje(BigDecimal.ZERO)
                        .build();
                porMedio.put(medio, resumen);
            }
            resumen.setMonto(redondear(fila.getTotal()));
            resumen.setCantidadOperaciones(fila.getTransacciones() == null ? 0L : fila.getTransacciones());
            totalReal = totalReal.add(resumen.getMonto());
        }
        for (IndicadoresGerencialesResponse.MedioPagoResumen resumen : porMedio.values()) {
            resumen.setPorcentaje(porcentaje(resumen.getMonto(), totalReal));
        }

        IndicadoresGerencialesResponse.ResumenPagosSimulados simulados = calcularPagosSimulados(inicioDt, finExclusivo);
        return new DatosPagos(new ArrayList<>(porMedio.values()), simulados, esFacturacionSimulada());
    }

    private IndicadoresGerencialesResponse.ResumenPagosSimulados calcularPagosSimulados(
            LocalDateTime inicioDt, LocalDateTime finExclusivo) {
        LocalDateTime finSimulados = finExclusivo.minusNanos(1);
        List<Object[]> filas = ventaPagoService.distribucionSimuladaPorMedioPago(inicioDt, finSimulados);
        BigDecimal total = redondear(ventaPagoService.totalSimuladoPorPeriodo(inicioDt, finSimulados));
        List<IndicadoresGerencialesResponse.MedioPagoResumen> porMedio = new ArrayList<>();
        long operaciones = 0L;
        for (Object[] fila : filas) {
            String medio = fila[0] == null ? "SIMULADO" : String.valueOf(fila[0]);
            BigDecimal monto = redondear((BigDecimal) fila[1]);
            long cantidad = fila[2] == null ? 0L : ((Number) fila[2]).longValue();
            operaciones += cantidad;
            porMedio.add(IndicadoresGerencialesResponse.MedioPagoResumen.builder()
                    .medioPago(medio)
                    .monto(monto)
                    .cantidadOperaciones(cantidad)
                    .porcentaje(porcentaje(monto, total))
                    .build());
        }
        return IndicadoresGerencialesResponse.ResumenPagosSimulados.builder()
                .total(total)
                .cantidadOperaciones(operaciones)
                .porMedioPago(porMedio)
                .build();
    }

    private boolean esFacturacionSimulada() {
        try {
            String proveedor = comprobanteConfiguracionService.obtenerConfiguracion().getProveedor();
            return proveedor != null && "SIMULADO".equalsIgnoreCase(proveedor.trim());
        } catch (BusinessException | IllegalArgumentException | DataAccessException e) {
            log.warn("No se pudo verificar el proveedor de comprobantes (RF33) para el panel gerencial: {}",
                    e.getMessage(), e);
            return false;
        }
    }

    // ================================================================
    // Foto actual: vencimientos (RF06) y stock bajo (RF06)
    // ================================================================

    private IndicadoresGerencialesResponse.Vencimientos calcularVencimientos(LocalDate hoy) {
        int umbralAlta = parametroEntero(CLAVE_UMBRAL_ALTA, DEFECTO_UMBRAL_ALTA);
        int umbralMedia = parametroEntero(CLAVE_UMBRAL_MEDIA, DEFECTO_UMBRAL_MEDIA);
        int umbralBaja = parametroEntero(CLAVE_UMBRAL_BAJA, DEFECTO_UMBRAL_BAJA);
        LocalDate limiteAlta = hoy.plusDays(umbralAlta);
        LocalDate limiteMedia = hoy.plusDays(umbralMedia);
        LocalDate limiteBaja = hoy.plusDays(umbralBaja);
        LocalDate limiteMaximo = hoy.plusDays(Math.max(umbralAlta, Math.max(umbralMedia, umbralBaja)));

        ConteosVencimientoProjection conteos = loteRepository.conteosVencimientoGerencial(
                hoy, limiteAlta, limiteMedia, limiteBaja);
        List<IndicadoresGerencialesResponse.VencimientoUrgente> urgentes = new ArrayList<>();
        for (Object[] fila : loteRepository.findTop10UrgentesGerencial(limiteMaximo)) {
            LocalDate fechaVencimiento = toLocalDate(fila[5]);
            urgentes.add(IndicadoresGerencialesResponse.VencimientoUrgente.builder()
                    .loteId(((Number) fila[0]).intValue())
                    .lote((String) fila[1])
                    .productoId(((Number) fila[2]).intValue())
                    .productoNombre((String) fila[3])
                    .stock(((Number) fila[4]).intValue())
                    .fechaVencimiento(fechaVencimiento)
                    .diasRestantes(fechaVencimiento == null ? 0L : ChronoUnit.DAYS.between(hoy, fechaVencimiento))
                    .vencido(fechaVencimiento != null && fechaVencimiento.isBefore(hoy))
                    .build());
        }

        return IndicadoresGerencialesResponse.Vencimientos.builder()
                .esFotoActual(true)
                .umbral30Dias(umbralAlta)
                .umbral60Dias(umbralMedia)
                .umbral90Dias(umbralBaja)
                .proximos30Dias(conteos.getProximos30() == null ? 0L : conteos.getProximos30())
                .proximos60Dias(conteos.getProximos60() == null ? 0L : conteos.getProximos60())
                .proximos90Dias(conteos.getProximos90() == null ? 0L : conteos.getProximos90())
                .vencidosConStock(conteos.getVencidos() == null ? 0L : conteos.getVencidos())
                .urgentes(urgentes)
                .build();
    }

    private IndicadoresGerencialesResponse.StockBajo calcularStockBajo() {
        List<IndicadoresGerencialesResponse.StockCritico> criticos = new ArrayList<>();
        for (Object[] fila : productoRepository.findProductosParaAlertaStockBajo()) {
            int stock = ((Number) fila[2]).intValue();
            int stockMinimo = fila[3] == null ? 0 : ((Number) fila[3]).intValue();
            criticos.add(IndicadoresGerencialesResponse.StockCritico.builder()
                    .productoId(((Number) fila[0]).intValue())
                    .productoNombre((String) fila[1])
                    .stock(stock)
                    .stockMinimo(stockMinimo)
                    .build());
        }
        long total = criticos.size();
        criticos.sort(Comparator
                .comparingInt((IndicadoresGerencialesResponse.StockCritico c) -> c.getStock() - c.getStockMinimo())
                .thenComparingInt(IndicadoresGerencialesResponse.StockCritico::getStock)
                .thenComparing(c -> c.getProductoNombre() == null ? "" : c.getProductoNombre()));
        List<IndicadoresGerencialesResponse.StockCritico> masCriticos =
                criticos.stream().limit(10).toList();
        return IndicadoresGerencialesResponse.StockBajo.builder()
                .esFotoActual(true)
                .totalProductos(total)
                .criticos(masCriticos)
                .build();
    }

    private int parametroEntero(String clave, int defecto) {
        String valor = parametroSistemaService.obtenerValorPorClave(clave);
        if (valor == null || valor.isBlank()) {
            return defecto;
        }
        try {
            return Math.max(0, Integer.parseInt(valor.trim()));
        } catch (NumberFormatException e) {
            log.warn("Parámetro {} con valor no numérico '{}'; se usa {}", clave, valor, defecto, e);
            return defecto;
        }
    }

    // ================================================================
    // Rotación (RF15) reutilizando el servicio existente
    // ================================================================

    private IndicadoresGerencialesResponse.RotacionIndicadores calcularRotacion(
            LocalDate inicio, LocalDate fin, Integer categoriaId) {
        try {
            ReporteRotacionPermanenciaResponse reporte = reporteService
                    .generarReporteRotacionPermanenciaPaginado(inicio, fin, categoriaId, 0, 5, "diasSinVentas,desc");
            if (reporte == null || reporte.getResumen() == null) {
                throw new IllegalStateException("El reporte de rotación (RF15) no devolvió resumen.");
            }
            ReporteRotacionPermanenciaResponse.ResumenRotacion resumen = reporte.getResumen();
            List<IndicadoresGerencialesResponse.ItemMasDiasSinVentas> masDias = new ArrayList<>();
            if (reporte.getProductos() != null) {
                for (ReporteRotacionPermanenciaResponse.ItemRotacion item : reporte.getProductos()) {
                    masDias.add(IndicadoresGerencialesResponse.ItemMasDiasSinVentas.builder()
                            .productoId(item.getProductoId())
                            .productoNombre(item.getProductoNombre())
                            .loteId(item.getLoteId())
                            .lote(item.getLote())
                            .diasSinVentas(item.getDiasSinVentas())
                            .rotacion(item.getRotacion())
                            .unidadesVendidas(item.getUnidadesVendidas())
                            .ultimaVenta(item.getUltimaVenta())
                            .build());
                }
            }
            return IndicadoresGerencialesResponse.RotacionIndicadores.builder()
                    .disponible(true)
                    .motivo(null)
                    .totalProductos(resumen.getTotalProductos())
                    .productosAlta(resumen.getProductosAlta())
                    .productosMedia(resumen.getProductosMedia())
                    .productosBaja(resumen.getProductosBaja())
                    .porcentajeProductosAlta(porcentaje(
                            BigDecimal.valueOf(resumen.getProductosAlta()), BigDecimal.valueOf(resumen.getTotalProductos())))
                    .porcentajeProductosMedia(porcentaje(
                            BigDecimal.valueOf(resumen.getProductosMedia()), BigDecimal.valueOf(resumen.getTotalProductos())))
                    .porcentajeProductosBaja(porcentaje(
                            BigDecimal.valueOf(resumen.getProductosBaja()), BigDecimal.valueOf(resumen.getTotalProductos())))
                    .totalLotes(resumen.getTotalLotes())
                    .lotesAlta(resumen.getLotesAlta())
                    .lotesMedia(resumen.getLotesMedia())
                    .lotesBaja(resumen.getLotesBaja())
                    .porcentajeLotesAlta(porcentaje(
                            BigDecimal.valueOf(resumen.getLotesAlta()), BigDecimal.valueOf(resumen.getTotalLotes())))
                    .porcentajeLotesMedia(porcentaje(
                            BigDecimal.valueOf(resumen.getLotesMedia()), BigDecimal.valueOf(resumen.getTotalLotes())))
                    .porcentajeLotesBaja(porcentaje(
                            BigDecimal.valueOf(resumen.getLotesBaja()), BigDecimal.valueOf(resumen.getTotalLotes())))
                    .masDiasSinVentas(masDias)
                    .build();
        } catch (BusinessException | IllegalArgumentException | IllegalStateException | DataAccessException e) {
            log.error("No se pudo calcular la sección de rotación (RF15) del panel gerencial: {}",
                    e.getMessage(), e);
            String detalle = e.getMessage() == null ? "" : " Motivo: " + recortar(e.getMessage(), 200);
            return IndicadoresGerencialesResponse.RotacionIndicadores.builder()
                    .disponible(false)
                    .motivo("Indicadores de rotación (RF15) no disponibles en este momento." + detalle)
                    .masDiasSinVentas(List.of())
                    .build();
        }
    }

    // ================================================================
    // Utilidades
    // ================================================================

    private String usuarioActual() {
        try {
            var usuario = securityUtils.getUsuarioAutenticado();
            String nombreCompleto = usuario.getNombreCompleto();
            return nombreCompleto == null || nombreCompleto.isBlank() ? usuario.getUsuario() : nombreCompleto;
        } catch (IllegalStateException | BusinessException e) {
            log.warn("No se pudo resolver el usuario autenticado para el PDF gerencial: {}", e.getMessage(), e);
            return "Sistema";
        }
    }

    private <T> T obtenerResultado(CompletableFuture<T> futuro, String seccion) {
        try {
            return futuro.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Se interrumpió el cálculo de {} del panel gerencial: {}", seccion, e.getMessage(), e);
            throw new BusinessException("Se interrumpió el cálculo de " + seccion + " del panel gerencial.", e);
        } catch (ExecutionException e) {
            Throwable causa = e.getCause() == null ? e : e.getCause();
            log.error("Error al calcular {} del panel gerencial: {}", seccion, causa.getMessage(), causa);
            if (causa instanceof BusinessException negocio) {
                throw negocio;
            }
            if (causa instanceof DataAccessException datos) {
                throw datos;
            }
            if (causa instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new BusinessException("Error al calcular " + seccion + " del panel gerencial.", causa);
        }
    }

    private BigDecimal variacion(BigDecimal actual, BigDecimal anterior) {
        if (anterior == null || anterior.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return redondear(actual.subtract(anterior)
                .divide(anterior, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)));
    }

    private BigDecimal porcentaje(BigDecimal parte, BigDecimal total) {
        BigDecimal base = nz(total);
        if (base.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return redondear(nz(parte).multiply(BigDecimal.valueOf(100))
                .divide(base, 2, RoundingMode.HALF_UP));
    }

    private BigDecimal redondear(BigDecimal valor) {
        return nz(valor).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal nz(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    private String recortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }

    private LocalDate toLocalDate(Object valor) {
        if (valor == null) {
            return null;
        }
        if (valor instanceof LocalDate fecha) {
            return fecha;
        }
        if (valor instanceof java.sql.Date fechaSql) {
            return fechaSql.toLocalDate();
        }
        if (valor instanceof LocalDateTime fechaHora) {
            return fechaHora.toLocalDate();
        }
        String texto = String.valueOf(valor);
        return texto.length() >= 10 ? LocalDate.parse(texto.substring(0, 10)) : null;
    }
}
