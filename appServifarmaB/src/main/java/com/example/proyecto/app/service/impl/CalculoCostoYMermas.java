package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.entity.Devolucion;
import com.example.proyecto.app.entity.Lote;
import com.example.proyecto.app.entity.MovimientoStock;
import com.example.proyecto.app.repository.DetalleVentaRepository;
import com.example.proyecto.app.repository.DevolucionRepository;
import com.example.proyecto.app.repository.LoteRepository;
import com.example.proyecto.app.repository.MovimientoStockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Cálculo único de costo de lo vendido y de mermas, compartido por el
 * reporte de rentabilidad (RF11) y el panel gerencial (RF38).
 *
 * <p>Costo de lo vendido = unidades vendidas x costo unitario del lote de
 * origen. Ese costo unitario es la foto guardada en cada detalle de venta
 * ({@code precio_compra_unitario}, tomada del lote FEFO al registrar la
 * venta), no el stock actual ni el costo del lote completo. Al costo bruto
 * se le resta el costo de las unidades devueltas en el período (RF32).</p>
 *
 * <p>Todos los métodos usan rangos semiabiertos [inicio, fin) sobre las
 * columnas de fecha para aprovechar los índices.</p>
 */
@Component
@RequiredArgsConstructor
public class CalculoCostoYMermas {

    private final DetalleVentaRepository detalleVentaRepository;
    private final DevolucionRepository devolucionRepository;
    private final MovimientoStockRepository movimientoStockRepository;
    private final LoteRepository loteRepository;

    /**
     * Costo neto de lo vendido en el rango: costo de las unidades vendidas
     * (ventas completadas) menos el costo de las unidades devueltas
     * (devoluciones aprobadas) dentro del mismo rango.
     */
    public BigDecimal costoVendidoNeto(LocalDateTime inicio, LocalDateTime finExclusivo, Integer categoriaId) {
        BigDecimal costoBruto = nz(detalleVentaRepository.sumCostoCompraSemio(inicio, finExclusivo, categoriaId));
        BigDecimal costoDevuelto = nz(devolucionRepository.sumCostoByPeriodoSemio(
                inicio, finExclusivo, Devolucion.Estado.aprobada, categoriaId));
        return costoBruto.subtract(costoDevuelto);
    }

    /**
     * Mermas del período con la misma definición histórica de Rentabilidad:
     * movimientos de tipo merma (cantidad x costo unitario del movimiento o,
     * si no tiene, precio de compra del lote) más el valor de los lotes
     * vencidos con stock cuya fecha de vencimiento cae en el período.
     * Se calcula con agregados en la base de datos, sin recorrer entidades.
     */
    public BigDecimal mermas(LocalDateTime inicio, LocalDateTime finExclusivo, Integer categoriaId) {
        BigDecimal porMovimientos = nz(movimientoStockRepository.sumMermasSemio(
                MovimientoStock.TipoMovimiento.merma, inicio, finExclusivo, categoriaId));
        BigDecimal porLotesVencidos = nz(loteRepository.sumCostoLotesVencidosSemio(
                inicio.toLocalDate(), finExclusivo.toLocalDate(), Lote.EstadoLote.vencido, categoriaId));
        return porMovimientos.add(porLotesVencidos);
    }

    private BigDecimal nz(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
