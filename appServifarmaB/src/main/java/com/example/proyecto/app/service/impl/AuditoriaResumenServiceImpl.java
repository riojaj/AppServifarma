package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.entity.Caja;
import com.example.proyecto.app.entity.MovimientoStock;
import com.example.proyecto.app.entity.Venta;
import com.example.proyecto.app.repository.CajaRepository;
import com.example.proyecto.app.repository.MovimientoStockRepository;
import com.example.proyecto.app.repository.VentaRepository;
import com.example.proyecto.app.service.AuditoriaResumenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuditoriaResumenServiceImpl implements AuditoriaResumenService {

    private final VentaRepository ventaRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final CajaRepository cajaRepository;

    @Override
    public Map<String, Object> obtenerResumenActividad(LocalDateTime inicio, LocalDateTime fin) {
        log.debug("Obteniendo resumen de actividad entre {} y {}", inicio, fin);

        Map<String, Object> resumen = new LinkedHashMap<>();

        BigDecimal totalVentas = ventaRepository.sumTotalByFechaBetweenAndEstado(
                inicio, fin, Venta.EstadoVenta.completada);
        Long totalTransacciones = ventaRepository.countByFechaBetweenAndEstado(
                inicio, fin, Venta.EstadoVenta.completada);
        Long totalAnuladas = ventaRepository.countByFechaBetweenAndEstado(
                inicio, fin, Venta.EstadoVenta.anulada);

        List<MovimientoStock> movimientos = movimientoStockRepository.findByFechaBetween(inicio, fin);
        Long totalMovimientos = (long) movimientos.size();

        List<Caja> cajas = cajaRepository.findByFechaCierreBetween(inicio, fin);
        Long totalCajas = (long) cajas.size();

        Map<MovimientoStock.TipoMovimiento, Long> movimientosPorTipo = movimientos.stream()
                .collect(Collectors.groupingBy(MovimientoStock::getTipoMovimiento, Collectors.counting()));

        resumen.put("fechaInicio", inicio);
        resumen.put("fechaFin", fin);
        resumen.put("totalVentas", totalVentas);
        resumen.put("totalTransacciones", totalTransacciones);
        resumen.put("totalAnuladas", totalAnuladas);
        resumen.put("totalMovimientosStock", totalMovimientos);
        resumen.put("movimientosPorTipo", movimientosPorTipo);
        resumen.put("totalCajasCerradas", totalCajas);

        return resumen;
    }
}
