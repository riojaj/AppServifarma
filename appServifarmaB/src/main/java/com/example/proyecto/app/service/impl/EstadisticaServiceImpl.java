package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.projection.AgrupacionVentaProjection;
import com.example.proyecto.app.dto.projection.CategoriaTopProjection;
import com.example.proyecto.app.dto.projection.DistribucionPagoProjection;
import com.example.proyecto.app.dto.projection.ProductoTopProjection;
import com.example.proyecto.app.dto.projection.ResumenVentaProjection;
import com.example.proyecto.app.dto.projection.SerieVentaProjection;
import com.example.proyecto.app.dto.response.AnalisisEstadisticasResponse;
import com.example.proyecto.app.entity.Devolucion;
import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.exception.ParametroInvalidoException;
import com.example.proyecto.app.repository.DetalleVentaRepository;
import com.example.proyecto.app.repository.DevolucionPagoRepository;
import com.example.proyecto.app.repository.DevolucionRepository;
import com.example.proyecto.app.repository.VentaRepository;
import com.example.proyecto.app.service.EstadisticaService;
import com.example.proyecto.app.service.VentaPagoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EstadisticaServiceImpl implements EstadisticaService {

    private final VentaRepository ventaRepository;

    private final DetalleVentaRepository detalleVentaRepository;

    private final VentaPagoService ventaPagoService;

    private final DevolucionRepository devolucionRepository;

    private final DevolucionPagoRepository devolucionPagoRepository;

    // ==============================
    // RESÚMENES PARA DASHBOARD
    // ==============================

    @Override
    public Map<String, Object> obtenerResumenDiario() {
        return obtenerResumenDiario(LocalDate.now());
    }

    @Override
    public Map<String, Object> obtenerResumenDiario(LocalDate fecha) {
        log.debug("Obteniendo resumen diario para: {}", fecha);

        LocalDateTime inicio = fecha.atStartOfDay();
        LocalDateTime fin = fecha.atTime(LocalTime.MAX);

        return buildResumen(inicio, fin);
    }

    @Override
    public Map<String, Object> obtenerResumenSemanal() {
        LocalDate hoy = LocalDate.now();
        LocalDate inicioSemana = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate finSemana = hoy.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));

        log.debug("Obteniendo resumen semanal desde {} hasta {}", inicioSemana, finSemana);

        LocalDateTime inicio = inicioSemana.atStartOfDay();
        LocalDateTime fin = finSemana.atTime(LocalTime.MAX);

        Map<String, Object> resumen = buildResumen(inicio, fin);
        resumen.put("inicioSemana", inicioSemana);
        resumen.put("finSemana", finSemana);
        return resumen;
    }

    @Override
    public Map<String, Object> obtenerResumenMensual() {
        LocalDate hoy = LocalDate.now();
        return obtenerResumenMensual(hoy.getYear(), hoy.getMonthValue());
    }

    @Override
    public Map<String, Object> obtenerResumenMensual(int anio, int mes) {
        LocalDate inicioMes = LocalDate.of(anio, mes, 1);
        LocalDate finMes = inicioMes.with(TemporalAdjusters.lastDayOfMonth());

        log.debug("Obteniendo resumen mensual para {}/{}", mes, anio);

        LocalDateTime inicio = inicioMes.atStartOfDay();
        LocalDateTime fin = finMes.atTime(LocalTime.MAX);

        Map<String, Object> resumen = buildResumen(inicio, fin);
        resumen.put("mes", mes);
        resumen.put("anio", anio);
        return resumen;
    }

    /**
     * Construye el mapa de resumen para un período dado.
     */
    private Map<String, Object> buildResumen(LocalDateTime inicio, LocalDateTime fin) {
        ResumenVentaProjection totales = ventaRepository.findResumenAnalisis(inicio, fin);
        BigDecimal devoluciones = devolucionRepository.sumMontoByPeriodo(
                inicio, fin, Devolucion.Estado.aprobada);
        BigDecimal totalVentas = totales.getTotal().subtract(devoluciones);
        Long totalTransacciones = totales.getTransacciones();

        BigDecimal ticketPromedio = BigDecimal.ZERO;
        if (totalTransacciones > 0) {
            ticketPromedio = totalVentas.divide(BigDecimal.valueOf(totalTransacciones), 2, RoundingMode.HALF_UP);
        }

        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("totalVentas", totalVentas);
        resumen.put("totalTransacciones", totalTransacciones);
        resumen.put("ticketPromedio", ticketPromedio);
        resumen.put("fechaInicio", inicio);
        resumen.put("fechaFin", fin);

        return resumen;
    }

    // ==============================
    // DISTRIBUCIÓN POR MEDIOS DE PAGO
    // ==============================

    @Override
    public List<Object[]> obtenerDistribucionMediosPago(LocalDateTime inicio, LocalDateTime fin) {
        log.debug("Obteniendo distribución de medios de pago entre {} y {}", inicio, fin);
        List<Object[]> brutos = ventaRepository.findTotalVentasAgrupadoPorMedioPago(
                inicio, fin, Venta.EstadoVenta.completada);
        List<Object[]> devoluciones = devolucionPagoRepository.sumMontoByPeriodoGroupMedio(
                inicio, fin, Devolucion.Estado.aprobada);

        Map<Venta.MedioPago, BigDecimal> devueltos = new HashMap<>();
        for (Object[] fila : devoluciones) {
            devueltos.merge((Venta.MedioPago) fila[0], (BigDecimal) fila[1], BigDecimal::add);
        }

        List<Object[]> resultado = new ArrayList<>();
        for (Object[] fila : brutos) {
            Venta.MedioPago medio = (Venta.MedioPago) fila[0];
            BigDecimal total = ((BigDecimal) fila[1]).subtract(
                    devueltos.getOrDefault(medio, BigDecimal.ZERO));
            long transacciones = ((Number) fila[2]).longValue();
            resultado.add(new Object[]{medio, total, transacciones});
        }
        return resultado;
    }

    @Override
    public List<Object[]> obtenerDistribucionMediosPagoDiario() {
        LocalDateTime inicio = LocalDate.now().atStartOfDay();
        LocalDateTime fin = LocalDate.now().atTime(LocalTime.MAX);
        return obtenerDistribucionMediosPago(inicio, fin);
    }

    @Override
    public List<Object[]> obtenerDistribucionMediosPagoSimulados(LocalDateTime inicio, LocalDateTime fin) {
        log.debug("Obteniendo distribución de pagos simulados entre {} y {}", inicio, fin);
        return ventaPagoService.distribucionSimuladaPorMedioPago(inicio, fin);
    }

    @Override
    public BigDecimal obtenerTotalPagosSimulados(LocalDateTime inicio, LocalDateTime fin) {
        log.debug("Calculando total de pagos simulados entre {} y {}", inicio, fin);
        return ventaPagoService.totalSimuladoPorPeriodo(inicio, fin);
    }

    // ==============================
    // TENDENCIAS POR HORA Y DÍA
    // ==============================

    @Override
    public List<Object[]> obtenerVentasPorHora(LocalDate fecha) {
        log.debug("Obteniendo ventas por hora para: {}", fecha);

        LocalDateTime inicio = fecha.atStartOfDay();
        LocalDateTime fin = fecha.atTime(LocalTime.MAX);

        // Nota: Este método debe existir en VentaRepository.
        // Agrupamos por HOUR(fecha) usando la función nativa de MySQL.
        // En JPQL usamos FUNCTION('HOUR', v.fecha)
        return ventaRepository.findTotalVentasAgrupadoPorHora(inicio, fin, Venta.EstadoVenta.completada);
    }

    @Override
    public List<Object[]> obtenerVentasPorDia(LocalDate inicio, LocalDate fin) {
        log.debug("Obteniendo ventas por día desde {} hasta {}", inicio, fin);

        LocalDateTime inicioDateTime = inicio.atStartOfDay();
        LocalDateTime finDateTime = fin.atTime(LocalTime.MAX);

        return ventaRepository.findTotalVentasAgrupadoPorDia(inicioDateTime, finDateTime, Venta.EstadoVenta.completada);
    }

    // ==============================
    // INDICADORES CLAVE (KPI)
    // ==============================

    @Override
    public BigDecimal obtenerTicketPromedio(LocalDateTime inicio, LocalDateTime fin) {
        log.debug("Calculando ticket promedio entre {} y {}", inicio, fin);

        BigDecimal totalVentas = ventaRepository.sumTotalByFechaBetweenAndEstado(
                        inicio, fin, Venta.EstadoVenta.completada)
                .subtract(devolucionRepository.sumMontoByPeriodo(
                        inicio, fin, Devolucion.Estado.aprobada));
        Long totalTransacciones = ventaRepository.countByFechaBetweenAndEstado(
                inicio, fin, Venta.EstadoVenta.completada);

        if (totalTransacciones == 0) {
            return BigDecimal.ZERO;
        }
        return totalVentas.divide(BigDecimal.valueOf(totalTransacciones), 2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal obtenerTotalVentas(LocalDateTime inicio, LocalDateTime fin) {
        log.debug("Calculando total de ventas entre {} y {}", inicio, fin);
        return ventaRepository.sumTotalByFechaBetweenAndEstado(inicio, fin, Venta.EstadoVenta.completada)
                .subtract(devolucionRepository.sumMontoByPeriodo(
                        inicio, fin, Devolucion.Estado.aprobada));
    }

    @Override
    public Long obtenerTotalTransacciones(LocalDateTime inicio, LocalDateTime fin) {
        log.debug("Contando transacciones entre {} y {}", inicio, fin);
        return ventaRepository.countByFechaBetweenAndEstado(inicio, fin, Venta.EstadoVenta.completada);
    }

    @Override
    public AnalisisEstadisticasResponse obtenerAnalisis(LocalDate inicio, LocalDate fin) {
        if (inicio == null || fin == null) {
            throw new ParametroInvalidoException("Debe indicar la fecha de inicio y la fecha de fin.");
        }
        if (inicio.isAfter(fin)) {
            throw new ParametroInvalidoException("La fecha de inicio no puede ser mayor a la fecha de fin.");
        }

        long diasPeriodo = ChronoUnit.DAYS.between(inicio, fin) + 1;
        LocalDateTime inicioActual = inicio.atStartOfDay();
        LocalDateTime finActual = fin.atTime(LocalTime.MAX);
        LocalDateTime inicioAnterior = inicio.minusDays(diasPeriodo).atStartOfDay();
        LocalDateTime finAnterior = inicio.minusDays(1).atTime(LocalTime.MAX);

        ResumenVentaProjection actual = ventaRepository.findResumenAnalisis(inicioActual, finActual);
        ResumenVentaProjection anterior = ventaRepository.findResumenAnalisis(inicioAnterior, finAnterior);

        BigDecimal totalVentas = redondear(actual.getTotal()).subtract(redondear(
                devolucionRepository.sumMontoByPeriodo(
                        inicioActual, finActual, Devolucion.Estado.aprobada)));
        long transacciones = actual.getTransacciones() == null ? 0L : actual.getTransacciones();
        BigDecimal ticketPromedio = calcularTicket(totalVentas, transacciones);

        BigDecimal totalVentasAnterior = redondear(anterior.getTotal()).subtract(redondear(
                devolucionRepository.sumMontoByPeriodo(
                        inicioAnterior, finAnterior, Devolucion.Estado.aprobada)));
        long transaccionesAnterior = anterior.getTransacciones() == null ? 0L : anterior.getTransacciones();
        BigDecimal ticketPromedioAnterior = calcularTicket(totalVentasAnterior, transaccionesAnterior);

        String granularidad = diasPeriodo <= 62 ? "dia" : "mes";
        List<SerieVentaProjection> serie = "dia".equals(granularidad)
                ? ventaRepository.findSerieDiariaAnalisis(inicioActual, finActual)
                : ventaRepository.findSerieMensualAnalisis(inicioActual, finActual);

        List<DistribucionPagoProjection> mediosPago =
                ventaRepository.findDistribucionMediosPagoAnalisis(inicioActual, finActual);

        List<Object[]> pagosSimulados = ventaPagoService.distribucionSimuladaPorMedioPago(
                inicioActual, finActual);
        BigDecimal totalPagosSimulados = ventaPagoService.totalSimuladoPorPeriodo(
                inicioActual, finActual);

        return AnalisisEstadisticasResponse.builder()
                .fechaInicio(inicio.toString())
                .fechaFin(fin.toString())
                .diasPeriodo(diasPeriodo)
                .granularidad(granularidad)
                .totalVentas(totalVentas)
                .totalTransacciones(transacciones)
                .ticketPromedio(ticketPromedio)
                .totalVentasAnterior(totalVentasAnterior)
                .transaccionesAnterior(transaccionesAnterior)
                .ticketPromedioAnterior(ticketPromedioAnterior)
                .variacionTotalVentas(variacion(totalVentas, totalVentasAnterior))
                .variacionTransacciones(variacion(BigDecimal.valueOf(transacciones),
                        BigDecimal.valueOf(transaccionesAnterior)))
                .variacionTicketPromedio(variacion(ticketPromedio, ticketPromedioAnterior))
                .serieVentas(mapearSerie(serie))
                .ventasPorHora(mapearAgrupacion(
                        ventaRepository.findVentasPorHoraAnalisis(inicioActual, finActual)))
                .ventasPorDiaSemana(mapearAgrupacion(
                        ventaRepository.findVentasPorDiaSemanaAnalisis(inicioActual, finActual)))
                .topProductos(mapearProductos(detalleVentaRepository.findTopProductosAnalisis(
                        inicioActual, finActual, 10)))
                .topCategorias(mapearCategorias(detalleVentaRepository.findTopCategoriasAnalisis(
                        inicioActual, finActual, 5)))
                .distribucionMediosPago(mapearMediosPago(mediosPago, totalVentas))
                .pagosSimulados(mapearPagosSimulados(pagosSimulados, totalPagosSimulados))
                .totalPagosSimulados(redondear(totalPagosSimulados))
                .ventasPorVendedor(mapearAgrupacion(
                        ventaRepository.findVentasPorVendedorAnalisis(inicioActual, finActual)))
                .build();
    }

    private BigDecimal calcularTicket(BigDecimal total, long transacciones) {
        if (transacciones == 0) {
            return BigDecimal.ZERO;
        }
        return redondear(total.divide(BigDecimal.valueOf(transacciones), 2, RoundingMode.HALF_UP));
    }

    private BigDecimal variacion(BigDecimal actual, BigDecimal anterior) {
        if (anterior == null || anterior.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return actual.subtract(anterior)
                .divide(anterior, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal redondear(BigDecimal valor) {
        if (valor == null) {
            return BigDecimal.ZERO;
        }
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private List<AnalisisEstadisticasResponse.SerieVenta> mapearSerie(List<SerieVentaProjection> serie) {
        if (serie == null) {
            return Collections.emptyList();
        }
        return serie.stream()
                .map(item -> AnalisisEstadisticasResponse.SerieVenta.builder()
                        .periodo(item.getPeriodo())
                        .total(redondear(item.getTotal()))
                        .transacciones(item.getTransacciones() == null ? 0L : item.getTransacciones())
                        .ticketPromedio(redondear(item.getTicketPromedio()))
                        .build())
                .collect(Collectors.toList());
    }

    private List<AnalisisEstadisticasResponse.AgrupacionVenta> mapearAgrupacion(
            List<AgrupacionVentaProjection> items) {
        if (items == null) {
            return Collections.emptyList();
        }
        return items.stream()
                .map(item -> AnalisisEstadisticasResponse.AgrupacionVenta.builder()
                        .etiqueta(item.getEtiqueta())
                        .total(redondear(item.getTotal()))
                        .transacciones(item.getTransacciones() == null ? 0L : item.getTransacciones())
                        .orden(item.getOrden() == null ? 0 : item.getOrden())
                        .build())
                .collect(Collectors.toList());
    }

    private List<AnalisisEstadisticasResponse.ProductoVenta> mapearProductos(
            List<ProductoTopProjection> items) {
        if (items == null) {
            return Collections.emptyList();
        }
        return items.stream()
                .map(item -> AnalisisEstadisticasResponse.ProductoVenta.builder()
                        .productoId(item.getProductoId())
                        .nombre(item.getProductoNombre())
                        .cantidad(item.getCantidadVendida() == null ? 0L : item.getCantidadVendida())
                        .totalFacturado(redondear(item.getTotalFacturado()))
                        .build())
                .collect(Collectors.toList());
    }

    private List<AnalisisEstadisticasResponse.CategoriaVenta> mapearCategorias(
            List<CategoriaTopProjection> items) {
        if (items == null) {
            return Collections.emptyList();
        }
        return items.stream()
                .map(item -> AnalisisEstadisticasResponse.CategoriaVenta.builder()
                        .nombre(item.getCategoriaNombre())
                        .totalFacturado(redondear(item.getTotalFacturado()))
                        .unidades(item.getUnidadesVendidas() == null ? 0L : item.getUnidadesVendidas())
                        .build())
                .collect(Collectors.toList());
    }

    private List<AnalisisEstadisticasResponse.MedioPagoVenta> mapearMediosPago(
            List<DistribucionPagoProjection> items, BigDecimal totalVentas) {
        if (items == null) {
            return Collections.emptyList();
        }
        boolean conVentas = totalVentas.compareTo(BigDecimal.ZERO) > 0;
        return items.stream()
                .map(item -> {
                    BigDecimal total = redondear(item.getTotal());
                    BigDecimal porcentaje = conVentas
                            ? total.multiply(BigDecimal.valueOf(100))
                            .divide(totalVentas, 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;
                    return AnalisisEstadisticasResponse.MedioPagoVenta.builder()
                            .medioPago(item.getMedioPago())
                            .total(total)
                            .transacciones(item.getTransacciones() == null ? 0L : item.getTransacciones())
                            .porcentaje(porcentaje)
                            .build();
                })
                .collect(Collectors.toList());
    }

    /**
     * Mapea la distribución de pagos simulados. Se etiqueta cada fila como SIMULADO
     * y se calcula su porcentaje solo sobre el total simulado, no sobre las ventas reales.
     */
    private List<AnalisisEstadisticasResponse.MedioPagoVenta> mapearPagosSimulados(
            List<Object[]> items, BigDecimal totalSimulado) {
        if (items == null) {
            return Collections.emptyList();
        }
        BigDecimal base = totalSimulado == null ? BigDecimal.ZERO : totalSimulado;
        boolean conBase = base.compareTo(BigDecimal.ZERO) > 0;
        return items.stream()
                .map(item -> {
                    String medio = item[0] == null ? "SIMULADO" : String.valueOf(item[0]);
                    BigDecimal total = redondear((BigDecimal) item[1]);
                    Long transacciones = item[2] == null ? 0L : ((Number) item[2]).longValue();
                    BigDecimal porcentaje = conBase
                            ? total.multiply(BigDecimal.valueOf(100))
                            .divide(base, 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;
                    return AnalisisEstadisticasResponse.MedioPagoVenta.builder()
                            .medioPago("SIMULADO - " + medio)
                            .total(total)
                            .transacciones(transacciones)
                            .porcentaje(porcentaje)
                            .build();
                })
                .collect(Collectors.toList());
    }
}