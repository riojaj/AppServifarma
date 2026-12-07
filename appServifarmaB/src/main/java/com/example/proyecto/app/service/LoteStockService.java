package com.example.proyecto.app.service;

import com.example.proyecto.app.dto.request.UbicacionCantidad;
import com.example.proyecto.app.dto.response.LoteUbicacionResponse;
import com.example.proyecto.app.entity.LoteUbicacion;
import com.example.proyecto.app.entity.Producto;
import com.example.proyecto.app.entity.Ubicacion;

import java.util.List;

/**
 * Punto único de actualización del stock de un lote y su desglose por
 * ubicaciones (RF36). Ningún otro servicio debe modificar {@code lotes.cantidad}
 * ni {@code lote_ubicaciones} directamente.
 *
 * <p>Estos métodos NO registran {@code movimiento_stock}: los flujos de
 * negocio (venta, compra, devolución, ajuste) siguen creando su movimiento y
 * aquí solo se sincroniza el saldo por ubicación.</p>
 */
public interface LoteStockService {

    /**
     * Resuelve y valida la ubicación de ingreso de un producto. Si es de cadena
     * de frío, solo admite ubicaciones de tipo REFRIGERADO.
     */
    Ubicacion resolverUbicacionIngreso(Producto producto, Integer ubicacionId);

    /**
     * Aumenta el stock total del lote y el saldo de la ubicación (por defecto
     * si {@code ubicacionId} es null).
     */
    void ingresar(Integer loteId, Integer ubicacionId, int cantidad, String motivo);

    /**
     * Reduce el stock total del lote y el saldo de la ubicación indicada.
     */
    void retirar(Integer loteId, Integer ubicacionId, int cantidad, String motivo);

    /**
     * Reduce el stock total del lote tomando unidades de sus ubicaciones según
     * la prioridad de picking (útil para mermas y ajustes sin ubicación explícita).
     */
    void retirarDesdeDisponibles(Integer loteId, int cantidad, String motivo);

    /**
     * Traslada unidades entre ubicaciones sin cambiar el stock total del lote.
     */
    void trasladar(Integer loteId, Integer origenId, Integer destinoId, int cantidad, String motivo);

    /**
     * Igual que {@link #trasladar(Integer, Integer, Integer, int, String)}, pero
     * enlaza el traslado registrado con su solicitud de transferencia (RF37).
     */
    void trasladar(Integer loteId, Integer origenId, Integer destinoId, int cantidad, String motivo,
                   Integer transferenciaId);

    /**
     * Reemplaza por completo la distribución de un lote entre ubicaciones.
     * La suma debe coincidir con el stock total.
     */
    void redistribuir(Integer loteId, List<UbicacionCantidad> distribucion, String motivo);

    /**
     * Salvaguarda: si un lote tiene stock pero ninguna fila de ubicación (datos
     * previos a RF36), coloca todo su saldo en la ubicación por defecto.
     */
    void asegurarSaldoInicial(Integer loteId);

    /**
     * Distribución actual del lote entre ubicaciones.
     */
    List<LoteUbicacionResponse> obtenerDistribucion(Integer loteId);

    /**
     * Ubicaciones con saldo de un lote ordenadas por la prioridad de picking
     * configurada (vitrina/estante antes que almacén).
     */
    List<LoteUbicacion> ubicacionesConSaldoPorPrioridad(Integer loteId);
}
